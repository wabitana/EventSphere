package com.eventsphere.eventsphere.interaction.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record EventCommentResponse(
        UUID id,
        UUID eventId,
        UUID parentCommentId,
        UUID authorId,
        String authorName,
        String authorRole,
        boolean organizerAuthor,
        String content,
        boolean edited,
        Instant createdAt,
        Instant updatedAt,
        List<EventCommentResponse> replies
) {
}
