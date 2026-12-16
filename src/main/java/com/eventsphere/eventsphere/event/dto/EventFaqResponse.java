package com.eventsphere.eventsphere.event.dto;

import java.util.UUID;

public record EventFaqResponse(
        UUID id,
        UUID eventId,
        String question,
        String answer,
        int sortOrder
) {
}
