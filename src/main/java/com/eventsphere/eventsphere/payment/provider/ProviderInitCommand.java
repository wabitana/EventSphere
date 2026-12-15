package com.eventsphere.eventsphere.payment.provider;

import java.math.BigDecimal;

public record ProviderInitCommand(
        String paymentReference,
        String bookingReference,
        BigDecimal amount,
        String currency,
        String customerEmail,
        String customerName,
        String returnUrl,
        String callbackUrl
) {
}
