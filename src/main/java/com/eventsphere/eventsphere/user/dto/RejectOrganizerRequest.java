package com.eventsphere.eventsphere.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RejectOrganizerRequest(
        @NotBlank(message = "Rejection reason is required")
        @Size(max = 500)
        String reason
) {
}
