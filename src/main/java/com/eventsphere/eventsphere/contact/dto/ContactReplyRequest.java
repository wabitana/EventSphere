package com.eventsphere.eventsphere.contact.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ContactReplyRequest(
        @NotBlank(message = "Reply message is required")
        @Size(max = 5000)
        String reply
) {
}
