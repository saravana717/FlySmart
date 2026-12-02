package com.flysmart.exception;

import java.time.Instant;
import java.util.Map;

/**
 * Standardized REST error payload returned by GlobalExceptionHandler.
 */
public record ApiErrorResponse(
        Instant timestamp,
        int status,
        String error,
        String message,
        String path,
        Map<String, String> fieldErrors
) {
    public ApiErrorResponse(Instant timestamp, int status, String error, String message, String path) {
        this(timestamp, status, error, message, path, null);
    }
}
