package com.quickbite.restaurant.dto;

/** A successful response means the authenticated caller may act for this restaurant. */
public record OwnershipCheckResponse(Long restaurantId, boolean authorized) {
}
