package com.quickbite.order.dto;

import java.math.BigDecimal;

import com.quickbite.order.entity.OrderItem;

/**
 * One line of an order as returned by the API.
 */
public record OrderItemResponse(
        Long menuItemId,
        String name,
        BigDecimal price,
        Integer quantity,
        BigDecimal lineTotal) {

    public static OrderItemResponse from(OrderItem item) {
        return new OrderItemResponse(
                item.getMenuItemId(),
                item.getName(),
                item.getPrice(),
                item.getQuantity(),
                item.getLineTotal());
    }
}
