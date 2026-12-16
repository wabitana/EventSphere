package com.eventsphere.eventsphere.waitlist.dto;

import java.time.Instant;
import java.util.UUID;

public record WaitlistEntryResponse(
        UUID id,
        UUID eventId,
        String eventTitle,
        UUID ticketTypeId,
        String ticketTypeName,
        UUID userId,
        String userName,
        String userEmail,
        Instant notifiedAt,
        Instant createdAt
) {
}
