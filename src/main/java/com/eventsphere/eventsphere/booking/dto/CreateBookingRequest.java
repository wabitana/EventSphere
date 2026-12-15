package com.eventsphere.eventsphere.booking.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;
import java.util.UUID;

public record CreateBookingRequest(
        @NotNull(message = "Event ID is required")
        UUID eventId,

        @NotEmpty(message = "At least one ticket item is required")
        List<@Valid BookingLineRequest> items
) {
}
