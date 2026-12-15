package com.eventsphere.eventsphere.payment.dto;

import com.eventsphere.eventsphere.payment.entity.PaymentProviderType;
import com.eventsphere.eventsphere.payment.entity.PaymentStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PaymentResponse(
        UUID id,
        UUID bookingId,
        String bookingReference,
        UUID userId,
        PaymentProviderType provider,
        String paymentReference,
        String providerReference,
        String checkoutUrl,
        BigDecimal amount,
        BigDecimal platformFeeAmount,
        BigDecimal refundedAmount,
        String currency,
        PaymentStatus status,
        Instant paidAt,
        String failureReason,
        Instant createdAt
) {
}
