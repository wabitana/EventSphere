package com.eventsphere.eventsphere.event.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public record CreateEventRequest(
        @NotBlank(message = "Event title is required")
        @Size(min = 3, max = 200)
        String title,

        @NotBlank(message = "Event description is required")
        @Size(min = 10, max = 10000)
        String description,

        @Size(max = 500)
        String coverImageUrl,

        @NotNull(message = "Category ID is required")
        UUID categoryId,

        @NotNull(message = "Venue ID is required")
        UUID venueId,

        @NotNull(message = "Start timestamp is required")
        Instant startAt,

        @NotNull(message = "End timestamp is required")
        Instant endAt,

        @NotNull(message = "Registration deadline is required")
        Instant registrationDeadline,

        @Size(max = 64)
        String timezone,

        @Min(value = 1, message = "Total capacity must be at least 1")
        int totalCapacity,

        @Pattern(regexp = "^[A-Z]{3}$", message = "Currency must be a 3-letter ISO-4217 code")
        String currency
) {
}
