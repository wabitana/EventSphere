package com.eventsphere.eventsphere.event.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EventAnnouncementRequest(
        @NotBlank(message = "Announcement title is required")
        @Size(max = 200)
        String title,

        @NotBlank(message = "Announcement message is required")
        @Size(max = 4000)
        String message
) {
}
