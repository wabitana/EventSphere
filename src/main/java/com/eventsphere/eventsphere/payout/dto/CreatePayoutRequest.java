package com.eventsphere.eventsphere.payout.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record CreatePayoutRequest(
        @NotNull(message = "Payout amount is required")
        @DecimalMin(value = "1.00", message = "Minimum payout request is 1.00")
        BigDecimal amount,

        @NotBlank(message = "Payout method is required")
        @Size(max = 40)
        String payoutMethod,

        @NotBlank(message = "Account / wallet destination is required")
        @Size(max = 400)
        String accountDetails
) {
}
