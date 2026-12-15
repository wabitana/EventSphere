package com.eventsphere.eventsphere.common.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdatePlatformSettingRequest(
        @NotBlank(message = "Setting value is required")
        @Size(max = 500)
        String value
) {
}
