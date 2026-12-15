package com.eventsphere.eventsphere.payment.provider;

import java.math.BigDecimal;

public record ProviderWebhookPayload(
        String providerEventId,
        String paymentReference,
        String providerReference,
        String status,
        BigDecimal amount,
        String currency
) {
}
