package com.eventsphere.eventsphere.enterprise.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EventSponsorRequest(
        @NotBlank(message = "Sponsor name is required")
        @Size(max = 160) String name,
        @Size(max = 40) String tier,
        @Size(max = 500) String logoUrl,
        @Size(max = 500) String websiteUrl,
        @Size(max = 250) String tagline,
        int sortOrder
) {
}
