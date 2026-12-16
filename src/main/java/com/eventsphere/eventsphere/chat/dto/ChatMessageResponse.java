package com.eventsphere.eventsphere.chat.dto;

import java.time.Instant;
import java.util.UUID;

public record ChatMessageResponse(
        UUID id,
        UUID conversationId,
        UUID senderId,
        String senderName,
        String senderRole,
        boolean sentByMe,
        String content,
        boolean read,
        Instant readAt,
        Instant createdAt
) {
}
