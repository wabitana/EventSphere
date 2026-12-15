package com.eventsphere.eventsphere.payment.provider;

import com.eventsphere.eventsphere.payment.entity.PaymentStatus;

import java.math.BigDecimal;

public record ProviderVerifyResult(
        PaymentStatus status,
        String providerReference,
        BigDecimal verifiedAmount,
        String currency,
        String message
) {
}
