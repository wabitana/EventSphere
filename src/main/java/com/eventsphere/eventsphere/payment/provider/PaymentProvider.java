package com.eventsphere.eventsphere.payment.provider;

import com.eventsphere.eventsphere.payment.entity.PaymentProviderType;

import java.util.Map;

/**
 * Provider-independent payment gateway adapter contract.
 */
public interface PaymentProvider {

    PaymentProviderType providerType();

    boolean isAvailable();

    ProviderInitResult initialize(ProviderInitCommand command);

    ProviderVerifyResult verify(String paymentReference, String providerReference);

    boolean verifyWebhookSignature(Map<String, String> headers, String rawBody);

    ProviderWebhookPayload parseWebhook(String rawBody);

    ProviderRefundResult refund(ProviderRefundCommand command);
}
