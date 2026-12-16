package com.eventsphere.eventsphere.chat.dto;

import java.time.Instant;
import java.util.UUID;

public record ChatConversationResponse(
        UUID id,
        UUID organizerId,
        String organizerName,
        UUID participantId,
        String participantName,
        String participantRole,
        UUID otherPartyId,
        String otherPartyName,
        String otherPartyRole,
        UUID eventId,
        String eventTitle,
        String subject,
        String lastMessagePreview,
        Instant lastMessageAt,
        long unreadCount
) {
}
