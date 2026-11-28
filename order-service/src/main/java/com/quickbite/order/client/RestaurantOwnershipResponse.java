package com.quickbite.order.client;

/** Response from Restaurant Service's caller-aware ownership check. */
public record RestaurantOwnershipResponse(Long restaurantId, boolean authorized) {
}
