package com.eventsphere.eventsphere.checkin.dto;

import java.time.Instant;
import java.util.UUID;

public record StaffAssignmentResponse(
        UUID id,
        UUID eventId,
        UUID staffUserId,
        String staffEmail,
        String staffFullName,
        boolean active,
        Instant createdAt
) {
}
