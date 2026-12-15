package com.eventsphere.eventsphere.review.dto;

import java.time.Instant;
import java.util.UUID;

public record ReviewResponse(
        UUID id,
        UUID eventId,
        String eventTitle,
        UUID attendeeId,
        String attendeeName,
        int rating,
        String comment,
        Instant createdAt
) {
}
