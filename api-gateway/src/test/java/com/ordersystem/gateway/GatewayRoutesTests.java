package com.ordersystem.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "security.jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY="
)
class GatewayRoutesTests {
    @Autowired
    private RouteLocator routeLocator;

    @Value("${local.server.port}")
    private int serverPort;

    @Test
    void registersRoutesForAllServices() {
        Set<String> routeIds = routeLocator.getRoutes()
                .map(route -> route.getId())
                .collectList()
                .block()
                .stream()
                .collect(java.util.stream.Collectors.toSet());

        assertTrue(routeIds.containsAll(Set.of(
                "user-auth",
                "user-profile",
                "order-service",
                "stock-service",
                "notification-service"
        )));
    }

    @Test
    void protectedRoutesRejectRequestsWithoutJwt() {
        WebTestClient.bindToServer()
                .baseUrl("http://localhost:" + serverPort)
                .build()
                .get()
                .uri("/api/orders/72")
                .exchange()
                .expectStatus()
                .isUnauthorized();
    }
}
