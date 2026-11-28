package com.quickbite.order.exception;

/**
 * Raised when an order cannot be found (HTTP 404).
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
