package com.eventsphere.eventsphere.common.dto;

/**
 * Field-level validation error entry included in error responses.
 */
public record FieldErrorDetail(
        String field,
        String message
) {
}
