package com.eventsphere.eventsphere.payment.provider;

public record ProviderRefundResult(
        boolean succeeded,
        String providerRefundReference,
        String message
) {
}
