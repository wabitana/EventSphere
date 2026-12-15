package com.eventsphere.eventsphere.checkin.entity;

/**
 * Outcome recorded for every QR validation attempt.
 */
public enum CheckinResult {
    SUCCESS,
    ALREADY_USED,
    INVALID,
    CANCELLED,
    REFUNDED,
    WRONG_EVENT,
    UNAUTHORIZED
}
