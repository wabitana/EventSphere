package com.eventsphere.eventsphere.interaction.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CreateEventCommentRequest(
        UUID parentCommentId,

        @NotBlank(message = "Comment cannot be empty")
        @Size(max = 2000, message = "Comment must be 2000 characters or fewer")
        String content
) {
}
