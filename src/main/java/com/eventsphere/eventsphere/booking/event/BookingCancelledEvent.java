package com.eventsphere.eventsphere.booking.event;

import java.util.UUID;

/**
 * Domain event published when a confirmed booking is cancelled so issued tickets are invalidated.
 */
public record BookingCancelledEvent(
        UUID bookingId,
        UUID eventId,
        UUID attendeeId
) {
}
