package com.quickbite.restaurant.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Full restaurant view including the complete menu.
 */
public record RestaurantDetail(
        Long id,
        String name,
        String tagline,
        String description,
        String cuisine,
        String city,
        String addressLine,
        String phone,
        BigDecimal rating,
        Integer deliveryTimeMinutes,
        BigDecimal priceForTwo,
        String imageUrl,
        String imageKeyword,
        List<MenuItemResponse> menu) {
}
