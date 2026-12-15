package com.eventsphere.eventsphere.booking.event;

import java.util.UUID;

/**
 * Domain event published after a booking transitions to CONFIRMED so digital ticket
 * generation and notifications execute cleanly after commit.
 */
public record BookingConfirmedEvent(
        UUID bookingId,
        UUID eventId,
        UUID attendeeId
) {
}
