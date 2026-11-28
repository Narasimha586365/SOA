package com.quickbite.order.dto;

import jakarta.validation.constraints.NotNull;

import com.quickbite.order.entity.OrderStatus;

/**
 * Request body of {@code PUT /api/orders/{id}/status} - used by the restaurant / admin side to
 * accept, reject or confirm an order.
 */
public record StatusUpdateRequest(

        @NotNull(message = "Status is required (ACCEPTED, REJECTED, CONFIRMED ...)")
        OrderStatus status) {
}
