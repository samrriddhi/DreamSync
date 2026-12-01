package com.dreamsync.security;

import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;

class JwtRegressionTest {
    private JwtService service(String secret, long expiration) {
        JwtService service = new JwtService();
        ReflectionTestUtils.setField(service, "secret", secret);
        ReflectionTestUtils.setField(service, "expiration", expiration);
        return service;
    }

    private static final String KEY = "test-only-signing-key-0123456789-abcdef";

    @Test
    void validTokenRoundTrip() {
        JwtService jwt = service(KEY, 60000);
        String token = jwt.generateToken("user@example.com");
        assertEquals("user@example.com", jwt.extractEmail(token));
        assertTrue(jwt.isTokenValid(token, "user@example.com"));
    }

    @Test
    void wrongIdentityRejected() {
        JwtService jwt = service(KEY, 60000);
        assertFalse(jwt.isTokenValid(jwt.generateToken("user@example.com"), "other@example.com"));
    }

    @Test
    void expiredTokenRejected() {
        JwtService jwt = service(KEY, -60000);
        assertThrows(JwtException.class, () -> jwt.isTokenValid(jwt.generateToken("user@example.com"), "user@example.com"));
    }

    @Test
    void wrongSignatureRejected() {
        JwtService jwt = service(KEY, 60000);
        JwtService other = service("different-test-signing-key-0123456789", 60000);
        assertThrows(JwtException.class, () -> other.extractEmail(jwt.generateToken("user@example.com")));
    }

    @Test
    void malformedTokenRejected() {
        assertThrows(JwtException.class, () -> service(KEY, 60000).extractEmail("not-a-jwt"));
    }
}
