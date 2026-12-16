package com.eventsphere.eventsphere.ticket.dto;

import java.time.Instant;
import java.util.UUID;

public record TicketTransferResponse(
        UUID ticketId,
        String previousSerial,
        String newSerial,
        String recipientEmail,
        String recipientName,
        Instant transferredAt
) {
}
