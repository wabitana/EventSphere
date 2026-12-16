package com.eventsphere.eventsphere.chat.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SendChatMessageRequest(
        @NotBlank(message = "Message cannot be empty")
        @Size(max = 4000, message = "Message cannot exceed 4000 characters")
        String content
) {
}
