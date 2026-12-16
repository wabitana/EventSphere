package com.eventsphere.eventsphere.enterprise.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record VotePollRequest(
        @NotNull(message = "Option ID is required")
        UUID optionId
) {
}
