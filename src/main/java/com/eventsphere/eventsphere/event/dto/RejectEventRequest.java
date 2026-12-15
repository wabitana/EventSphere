package com.eventsphere.eventsphere.event.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RejectEventRequest(
        @NotBlank(message = "Rejection reason is required")
        @Size(max = 500)
        String reason
) {
}
