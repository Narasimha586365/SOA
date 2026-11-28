package com.quickbite.order.exception;

import com.quickbite.order.entity.OrderStatus;

/**
 * Raised when an order status change is not allowed (HTTP 409 Conflict), for example trying to
 * confirm an order that was already rejected.
 */
public class InvalidOrderStateException extends RuntimeException {

    public InvalidOrderStateException(OrderStatus current, OrderStatus target) {
        super("Order cannot change status from " + current + " to " + target);
    }

    public InvalidOrderStateException(String message) {
        super(message);
    }
}
