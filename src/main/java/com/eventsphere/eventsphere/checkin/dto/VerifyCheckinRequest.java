package com.eventsphere.eventsphere.checkin.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record VerifyCheckinRequest(
        @NotNull(message = "Event ID is required")
        UUID eventId,

        @NotBlank(message = "QR code payload is required")
        String qrCode
) {
}
