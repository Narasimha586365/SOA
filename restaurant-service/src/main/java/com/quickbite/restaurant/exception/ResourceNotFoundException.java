package com.quickbite.restaurant.exception;

/**
 * Raised when a restaurant or menu item cannot be found (HTTP 404).
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
