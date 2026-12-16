package com.eventsphere.eventsphere.payout.dto;

import com.eventsphere.eventsphere.payout.entity.PayoutStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PayoutRequestResponse(
        UUID id,
        UUID organizerId,
        String organizerName,
        String organizerEmail,
        BigDecimal amount,
        String currency,
        String payoutMethod,
        String accountDetails,
        PayoutStatus status,
        String referenceCode,
        String adminNotes,
        Instant reviewedAt,
        Instant createdAt
) {
}
