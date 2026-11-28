package com.quickbite.auth.dto;

import java.time.Instant;

import com.quickbite.auth.entity.User;

/**
 * Safe projection of a user - the password hash is never exposed over the API.
 */
public record UserResponse(
        Long id,
        String name,
        String email,
        String role,
        boolean enabled,
        Instant createdAt) {

    public static UserResponse from(User user) {
        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole().name(),
                user.isEnabled(),
                user.getCreatedAt());
    }
}
