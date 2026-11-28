package com.quickbite.order.client;

/**
 * Minimal projection of the restaurant service response - only the fields the order service
 * needs are declared, unknown JSON properties are ignored.
 */
public record RestaurantClientResponse(
        Long id,
        String name,
        String cuisine,
        String city) {
}
