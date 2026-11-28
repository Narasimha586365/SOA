package com.quickbite.restaurant.dto;

import java.math.BigDecimal;

import com.quickbite.restaurant.entity.Restaurant;

/**
 * Compact restaurant card data used by the listing page.
 */
public record RestaurantSummary(
        Long id,
        String name,
        String tagline,
        String cuisine,
        String city,
        BigDecimal rating,
        Integer deliveryTimeMinutes,
        BigDecimal priceForTwo,
        String imageUrl,
        String imageKeyword,
        long menuItemCount) {

    public static RestaurantSummary of(Restaurant restaurant, long menuItemCount) {
        return new RestaurantSummary(
                restaurant.getId(),
                restaurant.getName(),
                restaurant.getTagline(),
                restaurant.getCuisine(),
                restaurant.getCity(),
                restaurant.getRating(),
                restaurant.getDeliveryTimeMinutes(),
                restaurant.getPriceForTwo(),
                restaurant.getImageUrl(),
                restaurant.getImageKeyword(),
                menuItemCount);
    }
}
