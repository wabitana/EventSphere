package com.eventsphere.eventsphere.payment.dto;

import com.eventsphere.eventsphere.payment.entity.PaymentTransactionType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PaymentTransactionResponse(
        UUID id,
        UUID paymentId,
        PaymentTransactionType transactionType,
        String status,
        BigDecimal amount,
        String currency,
        String providerReference,
        String gatewayMessage,
        Instant createdAt
) {
}
