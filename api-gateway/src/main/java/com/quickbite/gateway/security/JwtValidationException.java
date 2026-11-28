package com.quickbite.gateway.security;

/**
 * Thrown when a JWT is missing a required claim, is expired or has an invalid signature.
 */
public class JwtValidationException extends RuntimeException {

    public JwtValidationException(String message) {
        super(message);
    }

    public JwtValidationException(String message, Throwable cause) {
        super(message, cause);
    }
}
