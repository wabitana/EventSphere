package com.eventsphere.eventsphere.event.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;

public record EventSessionRequest(
        @NotBlank(message = "Session title is required")
        @Size(max = 200)
        String title,

        @Size(max = 150)
        String speakerName,

        @Size(max = 150)
        String roomOrStage,

        @Size(max = 2000)
        String description,

        @NotNull(message = "Start time is required")
        Instant startAt,

        @NotNull(message = "End time is required")
        Instant endAt
) {
}
