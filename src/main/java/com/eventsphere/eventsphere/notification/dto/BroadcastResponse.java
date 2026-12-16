package com.eventsphere.eventsphere.notification.dto;

import java.time.Instant;
import java.util.UUID;

public record BroadcastResponse(
        UUID id,
        String senderName,
        String senderRole,
        UUID eventId,
        String targetMode,
        String targetSummary,
        String subject,
        String body,
        int recipientCount,
        int emailedCount,
        Instant createdAt
) {
}
