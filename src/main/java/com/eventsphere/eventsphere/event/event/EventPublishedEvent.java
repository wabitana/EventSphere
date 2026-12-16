package com.eventsphere.eventsphere.event.event;

import java.util.UUID;

public record EventPublishedEvent(
        UUID eventId,
        UUID organizerId,
        String eventTitle
) {
}
