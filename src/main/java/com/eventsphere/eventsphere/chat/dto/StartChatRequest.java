package com.eventsphere.eventsphere.chat.dto;

import jakarta.validation.constraints.Size;

import java.util.UUID;

public record StartChatRequest(
        UUID organizerId,
        UUID targetUserId,
        UUID eventId,
        @Size(max = 200) String subject,
        @Size(max = 4000) String initialMessage
) {
}
