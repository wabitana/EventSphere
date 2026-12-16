package com.eventsphere.eventsphere.booking.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public record CreateBookingRequest(
        @NotNull(message = "Event ID is required")
        UUID eventId,

        @NotEmpty(message = "At least one ticket item is required")
        List<@Valid BookingLineRequest> items,

        @Size(max = 40, message = "Promo code cannot exceed 40 characters")
        String promoCode
) {
    public CreateBookingRequest(UUID eventId, List<BookingLineRequest> items) {
        this(eventId, items, null);
    }
}
