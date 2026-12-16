package com.eventsphere.eventsphere.interaction.dto;

import jakarta.validation.constraints.Size;

public record RecordShareRequest(
        @Size(max = 40)
        String channel
) {
}
