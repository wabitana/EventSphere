package com.eventsphere.eventsphere.notification.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public record SendBroadcastRequest(
        @NotBlank(message = "Target mode is required")
        String targetMode,

        UUID eventId,

        UUID ticketTypeId,

        String targetRole,

        String recipientEmail,

        List<UUID> recipientUserIds,

        @NotBlank(message = "Subject is required")
        @Size(max = 200)
        String subject,

        @NotBlank(message = "Message body is required")
        @Size(max = 10000)
        String body
) {
}
