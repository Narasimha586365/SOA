package com.quickbite.auth.exception;

/**
 * Raised when login fails because the email/password combination is wrong (HTTP 401).
 */
public class InvalidCredentialsException extends RuntimeException {

    public InvalidCredentialsException(String message) {
        super(message);
    }
}
