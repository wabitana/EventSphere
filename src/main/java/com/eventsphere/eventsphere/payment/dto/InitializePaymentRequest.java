package com.eventsphere.eventsphere.payment.dto;

import com.eventsphere.eventsphere.payment.entity.PaymentProviderType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record InitializePaymentRequest(
        @NotNull(message = "Booking ID is required")
        UUID bookingId,

        @NotNull(message = "Payment provider is required")
        PaymentProviderType provider,

        @Size(max = 500)
        String returnUrl
) {
}
