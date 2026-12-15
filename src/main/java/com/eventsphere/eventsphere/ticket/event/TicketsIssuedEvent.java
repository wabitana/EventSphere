package com.eventsphere.eventsphere.ticket.event;

import java.util.UUID;

/**
 * Domain event published once individual digital tickets have been issued for a confirmed booking.
 */
public record TicketsIssuedEvent(
        UUID bookingId,
        UUID eventId,
        UUID attendeeId,
        int ticketCount
) {
}
