package com.eventsphere.eventsphere.enterprise.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EventResourceRequest(
        @NotBlank(message = "Resource title is required")
        @Size(max = 200) String title,
        @Size(max = 500) String description,
        @Size(max = 40) String resourceType,
        @NotBlank(message = "Resource URL is required")
        @Size(max = 500) String resourceUrl,
        boolean attendeeOnly
) {
}
