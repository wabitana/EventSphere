package com.eventsphere.eventsphere.contact.dto;

import com.eventsphere.eventsphere.contact.entity.ContactMessageStatus;

import java.time.Instant;
import java.util.UUID;

public record ContactMessageResponse(
        UUID id,
        String senderName,
        String senderEmail,
        String subject,
        String category,
        String message,
        ContactMessageStatus status,
        String adminReply,
        Instant repliedAt,
        Instant createdAt
) {
}
