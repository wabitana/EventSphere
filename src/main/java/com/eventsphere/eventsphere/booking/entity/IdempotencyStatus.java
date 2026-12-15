package com.eventsphere.eventsphere.booking.entity;

/**
 * Execution state of an idempotent API operation.
 */
public enum IdempotencyStatus {
    IN_PROGRESS,
    COMPLETED,
    FAILED
}
