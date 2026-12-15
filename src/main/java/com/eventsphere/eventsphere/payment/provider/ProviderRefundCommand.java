package com.eventsphere.eventsphere.payment.provider;

import java.math.BigDecimal;

public record ProviderRefundCommand(
        String paymentReference,
        String providerReference,
        BigDecimal refundAmount,
        String currency,
        String reason
) {
}
