package com.quickbite.auth.security;

/**
 * Thrown when a JWT is expired, tampered with or missing required claims.
 */
public class JwtValidationException extends RuntimeException {

    public JwtValidationException(String message, Throwable cause) {
        super(message, cause);
    }

    public JwtValidationException(String message) {
        super(message);
    }
}
