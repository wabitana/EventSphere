package com.eventsphere.eventsphere.waitlist.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record JoinWaitlistRequest(
        @NotNull(message = "Event ID is required")
        UUID eventId,

        @NotNull(message = "Ticket type ID is required")
        UUID ticketTypeId
) {
}
