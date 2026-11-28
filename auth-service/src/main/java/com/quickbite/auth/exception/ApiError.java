package com.quickbite.auth.exception;

import java.time.OffsetDateTime;
import java.util.Map;

/**
 * Standard error payload returned by every DemandBite service.
 *
 * @param timestamp   moment the error was produced
 * @param status      HTTP status code
 * @param error       short HTTP reason phrase
 * @param message     human readable description
 * @param path        requested URI
 * @param fieldErrors per-field validation messages (only for 400 responses)
 */
public record ApiError(
        OffsetDateTime timestamp,
        int status,
        String error,
        String message,
        String path,
        Map<String, String> fieldErrors) {

    public static ApiError of(int status, String error, String message, String path) {
        return new ApiError(OffsetDateTime.now(), status, error, message, path, null);
    }

    public static ApiError withFieldErrors(int status, String error, String message, String path,
                                           Map<String, String> fieldErrors) {
        return new ApiError(OffsetDateTime.now(), status, error, message, path, fieldErrors);
    }
}
