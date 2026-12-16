package com.eventsphere.eventsphere.interaction.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public record BatchEngagementRequest(
        @NotEmpty(message = "At least one eventId is required")
        @Size(max = 50, message = "At most 50 event IDs per request")
        List<UUID> eventIds
) {
}
