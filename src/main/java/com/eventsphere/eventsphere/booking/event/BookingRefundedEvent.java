package com.eventsphere.eventsphere.booking.event;

import java.util.UUID;

/**
 * Domain event published when a confirmed booking is refunded so issued tickets can be invalidated.
 */
public record BookingRefundedEvent(
        UUID bookingId,
        UUID eventId,
        UUID attendeeId
) {
}
