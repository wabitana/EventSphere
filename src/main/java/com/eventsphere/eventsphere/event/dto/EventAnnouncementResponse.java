package com.eventsphere.eventsphere.event.dto;

import java.time.Instant;
import java.util.UUID;

public record EventAnnouncementResponse(
        UUID id,
        UUID eventId,
        String authorName,
        String title,
        String message,
        Instant createdAt
) {
}
