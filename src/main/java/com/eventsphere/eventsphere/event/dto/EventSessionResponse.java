package com.eventsphere.eventsphere.event.dto;

import java.time.Instant;
import java.util.UUID;

public record EventSessionResponse(
        UUID id,
        UUID eventId,
        String title,
        String speakerName,
        String roomOrStage,
        String description,
        Instant startAt,
        Instant endAt
) {
}
