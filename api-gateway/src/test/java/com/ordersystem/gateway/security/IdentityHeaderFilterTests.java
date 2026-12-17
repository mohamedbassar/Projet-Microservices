package com.ordersystem.gateway.security;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class IdentityHeaderFilterTests {
    private final IdentityHeaderFilter filter = new IdentityHeaderFilter();

    @Test
    void replacesClientSuppliedIdentityWithTheAuthenticatedSubject() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/orders")
                        .header(IdentityHeaderFilter.USER_ID_HEADER, "spoofed")
                        .build()
        );
        Jwt jwt = Jwt.withTokenValue("signed-token")
                .header("alg", "HS256")
                .subject("42")
                .build();
        JwtAuthenticationToken authentication = new JwtAuthenticationToken(jwt);
        AtomicReference<ServerWebExchange> forwardedExchange = new AtomicReference<>();
        GatewayFilterChain chain = forwarded -> {
            forwardedExchange.set(forwarded);
            return Mono.empty();
        };

        filter.filter(exchange, chain)
                .contextWrite(ReactiveSecurityContextHolder.withAuthentication(authentication))
                .block();

        assertEquals(
                "42",
                forwardedExchange.get().getRequest().getHeaders().getFirst(IdentityHeaderFilter.USER_ID_HEADER)
        );
    }

    @Test
    void removesUntrustedIdentityHeaderForAnonymousRequests() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/auth/login")
                        .header(IdentityHeaderFilter.USER_ID_HEADER, "spoofed")
                        .build()
        );
        AtomicReference<ServerWebExchange> forwardedExchange = new AtomicReference<>();
        GatewayFilterChain chain = forwarded -> {
            forwardedExchange.set(forwarded);
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        assertNull(forwardedExchange.get().getRequest().getHeaders()
                .getFirst(IdentityHeaderFilter.USER_ID_HEADER));
    }
}
