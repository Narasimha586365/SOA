package com.quickbite.auth.dto;

import java.time.Instant;

import com.quickbite.auth.entity.User;

/**
 * Response body of {@code POST /api/auth/login} - this is where the JWT is returned.
 *
 * <pre>
 * {
 *   "token": "eyJhbGciOiJIUzI1NiJ9...",
 *   "tokenType": "Bearer",
 *   "username": "student@gmail.com",
 *   "userId": 3,
 *   "name": "Narasimha",
 *   "email": "student@gmail.com",
 *   "role": "USER"
 * }
 * </pre>
 */
public record AuthResponse(
        String token,
        String tokenType,
        String username,
        Long userId,
        String name,
        String email,
        String role,
        Instant issuedAt,
        Instant expiresAt) {

    public static AuthResponse of(String token, Instant issuedAt, Instant expiresAt, User user) {
        return new AuthResponse(
                token,
                "Bearer",
                user.getEmail(),
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole().name(),
                issuedAt,
                expiresAt);
    }
}
