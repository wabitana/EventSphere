package com.eventsphere.eventsphere.checkin.dto;

import com.eventsphere.eventsphere.ticket.entity.IssuedTicketStatus;

import java.time.Instant;
import java.util.UUID;

public record AttendanceRecordResponse(
        UUID ticketId,
        String ticketSerial,
        String attendeeName,
        String attendeeEmail,
        String ticketTypeName,
        IssuedTicketStatus status,
        Instant issuedAt,
        Instant checkedInAt,
        String checkedInByName
) {
}
