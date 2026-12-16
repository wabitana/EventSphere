package com.eventsphere.eventsphere.payout.dto;

import com.eventsphere.eventsphere.common.dto.PagedResponse;

import java.math.BigDecimal;

public record OrganizerPayoutSummaryResponse(
        BigDecimal netEarnings,
        BigDecimal pendingOrApprovedPayouts,
        BigDecimal paidPayouts,
        BigDecimal availableToWithdraw,
        String currency,
        PagedResponse<PayoutRequestResponse> requests
) {
}
