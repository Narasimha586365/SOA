package com.quickbite.restaurant.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** Auth Service user id assigned by an administrator. */
public record RestaurantOwnerAssignmentRequest(
        @NotNull(message = "Owner user id is required")
        @Positive(message = "Owner user id must be positive")
        Long ownerUserId) {
}
