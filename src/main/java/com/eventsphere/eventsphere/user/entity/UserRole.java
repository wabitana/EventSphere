package com.eventsphere.eventsphere.user.entity;

/**
 * Platform-wide RBAC roles enforced by Spring Security and domain ownership checks.
 */
public enum UserRole {
    SUPER_ADMIN,
    ORGANIZER,
    ATTENDEE,
    EVENT_STAFF
}
