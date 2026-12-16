package com.eventsphere.eventsphere.payout.dto;

import com.eventsphere.eventsphere.payout.entity.PayoutStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReviewPayoutRequest(
        @NotNull(message = "Status is required")
        PayoutStatus status,

        @Size(max = 120)
        String referenceCode,

        @Size(max = 500)
        String adminNotes
) {
}
