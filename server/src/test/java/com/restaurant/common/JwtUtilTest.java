package com.restaurant.common;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

/**
 * JwtUtil 单元测试
 */
class JwtUtilTest {

    private JwtUtil jwtUtil;

    @BeforeEach
    void setUp() {
        jwtUtil = new JwtUtil();
        // 设置测试用的密钥和过期时间
        ReflectionTestUtils.setField(jwtUtil, "secret", "TestSecretKeyForJWTTokenGenerationMustBeLongEnough123456");
        ReflectionTestUtils.setField(jwtUtil, "expiration", 86400000L); // 24小时
    }

    @Test
    void testGenerateToken_Success() {
        // When
        String token = jwtUtil.generateToken(1L, "admin", "admin", 1L);

        // Then
        assertNotNull(token);
        assertFalse(token.isEmpty());
        assertTrue(token.contains("."));
    }

    @Test
    void testValidateToken_ValidToken() {
        // Given
        String token = jwtUtil.generateToken(1L, "admin", "admin", 1L);

        // When
        boolean isValid = jwtUtil.validateToken(token);

        // Then
        assertTrue(isValid);
    }

    @Test
    void testValidateToken_InvalidToken() {
        // Given
        String invalidToken = "invalid.token.here";

        // When
        boolean isValid = jwtUtil.validateToken(invalidToken);

        // Then
        assertFalse(isValid);
    }

    @Test
    void testValidateToken_ExpiredToken() {
        // Given - 创建一个过期时间很短的 token
        ReflectionTestUtils.setField(jwtUtil, "expiration", 0L);
        String token = jwtUtil.generateToken(1L, "admin", "admin", 1L);

        // 等待一小段时间确保 token 过期
        try { Thread.sleep(10); } catch (InterruptedException ignored) {}

        // When
        boolean isValid = jwtUtil.validateToken(token);

        // Then
        assertFalse(isValid);
    }

    @Test
    void testGetUserId_Success() {
        // Given
        String token = jwtUtil.generateToken(123L, "admin", "admin", 1L);

        // When
        Long userId = jwtUtil.getUserId(token);

        // Then
        assertEquals(123L, userId);
    }

    @Test
    void testGetUsername_Success() {
        // Given
        String token = jwtUtil.generateToken(1L, "testuser", "admin", 1L);

        // When
        String username = jwtUtil.getUsername(token);

        // Then
        assertEquals("testuser", username);
    }

    @Test
    void testGetRole_Success() {
        // Given
        String token = jwtUtil.generateToken(1L, "admin", "manager", 1L);

        // When
        String role = jwtUtil.getRole(token);

        // Then
        assertEquals("manager", role);
    }

    @Test
    void testGetRestaurantId_Success() {
        // Given
        String token = jwtUtil.generateToken(1L, "admin", "admin", 42L);

        // When
        Long restaurantId = jwtUtil.getRestaurantId(token);

        // Then
        assertEquals(42L, restaurantId);
    }

    @Test
    void testGetRestaurantId_Null() {
        // Given - 超级管理员没有 restaurantId
        String token = jwtUtil.generateToken(1L, "superadmin", "super_admin", null);

        // When
        Long restaurantId = jwtUtil.getRestaurantId(token);

        // Then
        assertNull(restaurantId);
    }

    @Test
    void testParseToken_AllClaims() {
        // Given
        String token = jwtUtil.generateToken(100L, "testuser", "kitchen", 5L);

        // When
        Long userId = jwtUtil.getUserId(token);
        String username = jwtUtil.getUsername(token);
        String role = jwtUtil.getRole(token);
        Long restaurantId = jwtUtil.getRestaurantId(token);

        // Then
        assertEquals(100L, userId);
        assertEquals("testuser", username);
        assertEquals("kitchen", role);
        assertEquals(5L, restaurantId);
    }
}
