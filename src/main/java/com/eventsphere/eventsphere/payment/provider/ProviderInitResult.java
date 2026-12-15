package com.eventsphere.eventsphere.payment.provider;

public record ProviderInitResult(
        String providerReference,
        String checkoutUrl,
        String message
) {
}
