package com.quickbite.auth.dto;

import jakarta.validation.constraints.NotNull;

import com.quickbite.auth.entity.Role;

/** Role changes requested by an authenticated administrator. */
public record RoleUpdateRequest(
        @NotNull(message = "Role is required")
        Role role) {
}
