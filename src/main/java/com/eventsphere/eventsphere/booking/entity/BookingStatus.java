package com.eventsphere.eventsphere.booking.entity;

/**
 * Booking reservation and payment confirmation lifecycle states.
 */
public enum BookingStatus {
    PENDING,
    CONFIRMED,
    EXPIRED,
    CANCELLED,
    REFUNDED
}
