package com.quickbite.auth.exception;

/**
 * Raised when a registration is attempted with an email that already exists (HTTP 409).
 */
public class EmailAlreadyRegisteredException extends RuntimeException {

    public EmailAlreadyRegisteredException(String email) {
        super("Email is already registered: " + email);
    }
}
