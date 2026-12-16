package com.eventsphere.eventsphere.enterprise.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record EventNetworkingProfileRequest(
        @NotBlank(message = "Headline is required")
        @Size(max = 160) String headline,
        @Size(max = 150) String company,
        @Size(max = 500) String linkedinUrl,
        @Size(max = 300) String interests,
        @Size(max = 120) String lookingFor
) {
}
