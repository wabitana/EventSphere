package com.eventsphere.eventsphere.common.dto;

import java.time.Instant;
import java.util.UUID;

public record PlatformSettingResponse(
        UUID id,
        String settingKey,
        String settingValue,
        String description,
        Instant updatedAt
) {
}
