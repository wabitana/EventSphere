package com.eventsphere.eventsphere.event.entity;

/**
 * Event publication and moderation lifecycle states.
 */
public enum EventStatus {
    DRAFT,
    PENDING_APPROVAL,
    PUBLISHED,
    REJECTED,
    CANCELLED,
    COMPLETED
}
