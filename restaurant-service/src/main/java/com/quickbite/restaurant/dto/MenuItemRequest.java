package com.quickbite.restaurant.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.quickbite.restaurant.entity.MenuCategory;

/**
 * Request body used when creating or updating a menu item.
 */
public record MenuItemRequest(

        @NotBlank(message = "Item name is required")
        @Size(max = 120, message = "Item name must not exceed 120 characters")
        String name,

        @Size(max = 400, message = "Description must not exceed 400 characters")
        String description,

        @NotNull(message = "Category is required (STARTER, MAIN_COURSE, DESSERT, BEVERAGE)")
        MenuCategory category,

        @NotNull(message = "Price is required")
        @DecimalMin(value = "1.0", message = "Price must be greater than zero")
        @Digits(integer = 8, fraction = 2, message = "Price may have at most 8 digits and 2 decimals")
        BigDecimal price,

        boolean vegetarian,

        Boolean available) {
}
