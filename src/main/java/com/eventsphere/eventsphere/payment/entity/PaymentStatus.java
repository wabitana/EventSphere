package com.eventsphere.eventsphere.payment.entity;

/**
 * Payment lifecycle states managed exclusively through verified server-side transitions.
 */
public enum PaymentStatus {
    INITIALIZED,
    PENDING,
    SUCCEEDED,
    FAILED,
    REFUNDED,
    PARTIALLY_REFUNDED
}
