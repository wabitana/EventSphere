package com.eventsphere.eventsphere.common.dto;

import java.time.Instant;
import java.util.List;

/**
 * Standardized error response payload returned by {@link com.eventsphere.eventsphere.common.exception.GlobalExceptionHandler}.
 */
public record ApiErrorResponse(
        boolean success,
        int status,
        String error,
        String message,
        String path,
        Instant timestamp,
        List<FieldErrorDetail> fieldErrors
) {

    public static ApiErrorResponse of(int status, String error, String message, String path) {
        return new ApiErrorResponse(false, status, error, message, path, Instant.now(), List.of());
    }

    public static ApiErrorResponse of(
            int status,
            String error,
            String message,
            String path,
            List<FieldErrorDetail> fieldErrors
    ) {
        return new ApiErrorResponse(false, status, error, message, path, Instant.now(), fieldErrors);
    }
}
