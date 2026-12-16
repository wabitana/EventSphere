package com.eventsphere.eventsphere.enterprise.dto;

import java.time.Instant;
import java.util.UUID;

public record EventResourceResponse(
        UUID id,
        UUID eventId,
        String title,
        String description,
        String resourceType,
        String resourceUrl,
        boolean attendeeOnly,
        boolean accessible,
        Instant createdAt
) {
}
