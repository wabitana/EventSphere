package com.eventsphere.eventsphere.auth.dto;

import jakarta.validation.constraints.NotBlank;

public record VerifyTwoFactorRequest(
        @NotBlank(message = "Challenge token is required")
        String challengeToken,

        @NotBlank(message = "Verification code is required")
        String code
) {
}
