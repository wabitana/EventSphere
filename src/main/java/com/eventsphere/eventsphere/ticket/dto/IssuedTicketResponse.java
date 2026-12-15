package com.eventsphere.eventsphere.ticket.dto;

import com.eventsphere.eventsphere.ticket.entity.IssuedTicketStatus;

import java.time.Instant;
import java.util.UUID;

public record IssuedTicketResponse(
        UUID id,
        UUID bookingId,
        String bookingReference,
        UUID eventId,
        String eventTitle,
        Instant eventStartAt,
        String eventTimezone,
        String venueName,
        String venueCity,
        UUID ticketTypeId,
        String ticketTypeName,
        UUID attendeeId,
        String attendeeName,
        String ticketSerial,
        String qrPayload,
        IssuedTicketStatus status,
        Instant issuedAt,
        Instant checkedInAt
) {
}
