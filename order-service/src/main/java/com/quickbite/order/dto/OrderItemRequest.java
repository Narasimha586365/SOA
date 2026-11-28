package com.quickbite.order.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * One dish inside {@link PlaceOrderRequest}.
 */
public record OrderItemRequest(

        Long menuItemId,

        @NotBlank(message = "Item name is required")
        @Size(max = 120, message = "Item name must not exceed 120 characters")
        String name,

        @NotNull(message = "Item price is required")
        @DecimalMin(value = "1.0", message = "Item price must be greater than zero")
        BigDecimal price,

        @NotNull(message = "Quantity is required")
        @Min(value = 1, message = "Quantity must be at least 1")
        @Max(value = 20, message = "You can order at most 20 units of one item")
        Integer quantity) {
}
