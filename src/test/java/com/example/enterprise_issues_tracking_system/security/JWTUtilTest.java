package com.example.enterprise_issues_tracking_system.security;

import com.example.enterprise_issues_tracking_system.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

class JWTUtilTest {

    private static final String SECRET = "test-secret-test-secret-test-secret-123456";

    private JWTUtil jwtUtil;

    private JWTUtil newUtil(String secret, long expirationMs) {
        JWTUtil util = new JWTUtil();
        ReflectionTestUtils.setField(util, "secretKey", secret);
        ReflectionTestUtils.setField(util, "expiration", expirationMs);
        return util;
    }

    private User userWithId(Long id) {
        User user = new User();
        user.setId(id);
        return user;
    }

    @BeforeEach
    void setUp() {
        jwtUtil = newUtil(SECRET, 900_000L);
    }

    @Test
    void generateAccessToken_shouldProduceAValidTokenCarryingTheUserId() {
        String token = jwtUtil.generateAccessToken(userWithId(42L));

        assertTrue(jwtUtil.isTokenValid(token));
        assertEquals(42L, jwtUtil.extractUserId(token));
        assertTrue(jwtUtil.extractExpiration(token).getTime() > System.currentTimeMillis());
    }

    @Test
    void isTokenValid_whenTokenIsExpired_shouldReturnFalse() {
        JWTUtil shortLived = newUtil(SECRET, -1000L);

        String token = shortLived.generateAccessToken(userWithId(1L));

        assertFalse(shortLived.isTokenValid(token));
    }

    @Test
    void isTokenValid_whenSignedWithAnotherKey_shouldReturnFalse() {
        JWTUtil other = newUtil("another-secret-another-secret-abcdef-987654", 900_000L);

        String forged = other.generateAccessToken(userWithId(1L));

        assertFalse(jwtUtil.isTokenValid(forged));
    }

    @Test
    void isTokenValid_whenTokenIsGarbage_shouldReturnFalse() {
        assertFalse(jwtUtil.isTokenValid("not.a.token"));
        assertFalse(jwtUtil.isTokenValid(""));
    }

    @Test
    void validateSecret_whenShorterThan32Bytes_shouldFailAtStartup() {
        JWTUtil weak = newUtil("too-short", 900_000L);

        assertThrows(IllegalStateException.class, weak::validateSecret);
    }

    @Test
    void validateSecret_whenLongEnough_shouldPass() {
        assertDoesNotThrow(jwtUtil::validateSecret);
    }
}