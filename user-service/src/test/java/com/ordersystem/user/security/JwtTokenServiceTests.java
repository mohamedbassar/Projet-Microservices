package com.ordersystem.user.security;

import com.ordersystem.user.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import static org.junit.jupiter.api.Assertions.assertEquals;

class JwtTokenServiceTests {
    @Test
    void generatedTokenIsSignedAndContainsTheUserIdentity() {
        SecretKey key = new SecretKeySpec(new byte[32], "HmacSHA256");
        JwtEncoder encoder = NimbusJwtEncoder.withSecretKey(key).algorithm(MacAlgorithm.HS256).build();
        JwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
        User user = new User("Jane", "Doe", "jane@example.com", "bcrypt-hash");
        ReflectionTestUtils.setField(user, "id", 72L);

        String token = new JwtTokenService(encoder, 3600).generateToken(user);

        var decodedToken = decoder.decode(token);
        assertEquals("72", decodedToken.getSubject());
        assertEquals("jane@example.com", decodedToken.getClaimAsString("email"));
        assertEquals("72", decodedToken.getClaim("userId").toString());
    }
}
