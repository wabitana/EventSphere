package com.eventsphere.eventsphere.checkin.dto;

import com.eventsphere.eventsphere.checkin.entity.CheckinResult;

import java.time.Instant;
import java.util.UUID;

public record CheckinLogResponse(
        UUID id,
        UUID eventId,
        UUID issuedTicketId,
        String ticketSerial,
        UUID staffUserId,
        String staffName,
        CheckinResult result,
        String notes,
        Instant scannedAt
) {
}
