package com.quickbite.restaurant.dto;

import java.math.BigDecimal;

import com.quickbite.restaurant.entity.MenuItem;

/**
 * Menu item returned by the API.
 */
public record MenuItemResponse(
        Long id,
        Long restaurantId,
        String restaurantName,
        String name,
        String description,
        String category,
        BigDecimal price,
        boolean vegetarian,
        boolean available) {

    public static MenuItemResponse from(MenuItem item) {
        return new MenuItemResponse(
                item.getId(),
                item.getRestaurant().getId(),
                item.getRestaurant().getName(),
                item.getName(),
                item.getDescription(),
                item.getCategory().name(),
                item.getPrice(),
                item.isVegetarian(),
                item.isAvailable());
    }
}
