package com.eventsphere.eventsphere.chat.dto;

import java.util.UUID;

public record ChatContactResponse(
        UUID userId,
        String fullName,
        String role,
        String organizationName,
        String contextLabel,
        UUID suggestedEventId
) {
}
