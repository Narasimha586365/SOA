package com.quickbite.order.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.quickbite.order.entity.Order;

/**
 * Order returned by the API.
 */
public record OrderResponse(
        Long id,
        String orderCode,
        Long userId,
        String customerName,
        Long restaurantId,
        String restaurantName,
        String deliveryAddress,
        List<OrderItemResponse> items,
        BigDecimal totalAmount,
        String status,
        String paymentMethod,
        String paymentId,
        Instant createdAt,
        Instant updatedAt) {

    public static OrderResponse from(Order order) {
        return new OrderResponse(
                order.getId(),
                order.getOrderCode(),
                order.getUserId(),
                order.getCustomerName(),
                order.getRestaurantId(),
                order.getRestaurantName(),
                order.getDeliveryAddress(),
                order.getItems().stream().map(OrderItemResponse::from).toList(),
                order.getTotalAmount(),
                order.getStatus().name(),
                order.getPaymentMethod() == null ? null : order.getPaymentMethod().name(),
                order.getPaymentId(),
                order.getCreatedAt(),
                order.getUpdatedAt());
    }
}
