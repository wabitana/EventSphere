package com.eventsphere.eventsphere.payment.dto;

import jakarta.validation.constraints.NotBlank;

public record SandboxSettleRequest(
        @NotBlank(message = "Payment reference is required")
        String paymentReference,

        boolean succeed
) {
}
