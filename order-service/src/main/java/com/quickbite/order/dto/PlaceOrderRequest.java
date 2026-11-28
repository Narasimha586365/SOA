package com.quickbite.order.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.quickbite.order.entity.PaymentMethod;

/**
 * Request body of {@code POST /api/orders}.
 *
 * <p>The customer id and name are NOT part of the body - they are read from the JWT, so a
 * client can never place an order for another user.</p>
 */
public record PlaceOrderRequest(

        @NotNull(message = "Restaurant id is required")
        Long restaurantId,

        /** Optional - used as a fallback when RESTAURANT-SERVICE cannot be reached. */
        String restaurantName,

        @NotBlank(message = "Delivery address is required")
        @Size(min = 10, max = 300, message = "Delivery address must be between 10 and 300 characters")
        String deliveryAddress,

        @NotNull(message = "Payment method is required (COD, CARD, UPI, NETBANKING, WALLET)")
        PaymentMethod paymentMethod,

        @NotEmpty(message = "An order must contain at least one item")
        List<@Valid OrderItemRequest> items) {
}
