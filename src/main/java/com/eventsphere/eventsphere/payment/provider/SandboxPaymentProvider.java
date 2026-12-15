package com.eventsphere.eventsphere.payment.provider;

import com.eventsphere.eventsphere.common.exception.BadRequestException;
import com.eventsphere.eventsphere.config.AppProperties;
import com.eventsphere.eventsphere.payment.entity.PaymentProviderType;
import com.eventsphere.eventsphere.payment.entity.PaymentStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Isolated development/test payment provider adapter; disabled in production profiles.
 */
@Component
public class SandboxPaymentProvider implements PaymentProvider {

    private final AppProperties appProperties;
    private final JsonMapper jsonMapper;
    private final Map<String, SandboxState> sandboxStates = new ConcurrentHashMap<>();

    public SandboxPaymentProvider(AppProperties appProperties, JsonMapper jsonMapper) {
        this.appProperties = appProperties;
        this.jsonMapper = jsonMapper;
    }

    @Override
    public PaymentProviderType providerType() {
        return PaymentProviderType.SANDBOX;
    }

    @Override
    public boolean isAvailable() {
        return appProperties.getPayment().getSandbox().isEnabled();
    }

    @Override
    public ProviderInitResult initialize(ProviderInitCommand command) {
        String providerRef = "SBX-" + UUID.randomUUID().toString().substring(0, 12).toUpperCase();
        sandboxStates.put(command.paymentReference(), new SandboxState(
                providerRef, PaymentStatus.PENDING, command.amount(), command.currency()
        ));
        String checkoutUrl = UriComponentsBuilder.fromUriString(appProperties.getFrontendUrl())
                .path("/checkout/sandbox")
                .queryParam("ref", command.paymentReference())
                .queryParam("booking", command.bookingReference())
                .build()
                .toUriString();
        return new ProviderInitResult(providerRef, checkoutUrl, "Sandbox checkout initialized");
    }

    @Override
    public ProviderVerifyResult verify(String paymentReference, String providerReference) {
        SandboxState state = sandboxStates.get(paymentReference);
        if (state == null) {
            return new ProviderVerifyResult(PaymentStatus.PENDING, providerReference, BigDecimal.ZERO, "ETB", "Sandbox payment pending");
        }
        return new ProviderVerifyResult(
                state.status(),
                state.providerReference(),
                state.amount(),
                state.currency(),
                "Sandbox verification status: " + state.status()
        );
    }

    @Override
    public boolean verifyWebhookSignature(Map<String, String> headers, String rawBody) {
        String signature = HmacSignatureVerifier.findHeaderIgnoreCase(headers, "X-Sandbox-Signature");
        return HmacSignatureVerifier.verifyHexSignature(
                appProperties.getPayment().getSandbox().getWebhookSecret(),
                rawBody,
                signature
        );
    }

    @Override
    public ProviderWebhookPayload parseWebhook(String rawBody) {
        try {
            JsonNode root = jsonMapper.readTree(rawBody);
            String eventId = root.path("eventId").asText("");
            String paymentReference = root.path("paymentReference").asText("");
            String providerReference = root.path("providerReference").asText("");
            String statusStr = root.path("status").asText("PENDING").toUpperCase();
            BigDecimal amount = root.hasNonNull("amount") ? root.get("amount").decimalValue() : BigDecimal.ZERO;
            String currency = root.path("currency").asText("ETB");

            if (eventId.isBlank() || paymentReference.isBlank()) {
                throw new BadRequestException("Webhook payload missing eventId or paymentReference");
            }

            PaymentStatus mappedStatus = "SUCCEEDED".equals(statusStr) ? PaymentStatus.SUCCEEDED : PaymentStatus.FAILED;
            SandboxState existing = sandboxStates.get(paymentReference);
            String effectiveProviderRef = existing != null ? existing.providerReference() : providerReference;
            sandboxStates.put(paymentReference, new SandboxState(effectiveProviderRef, mappedStatus, amount, currency));

            return new ProviderWebhookPayload(eventId, paymentReference, effectiveProviderRef, statusStr, amount, currency);
        } catch (BadRequestException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BadRequestException("Malformed sandbox webhook payload");
        }
    }

    @Override
    public ProviderRefundResult refund(ProviderRefundCommand command) {
        SandboxState existing = sandboxStates.get(command.paymentReference());
        if (existing != null) {
            sandboxStates.put(command.paymentReference(), new SandboxState(
                    existing.providerReference(), PaymentStatus.REFUNDED, existing.amount(), existing.currency()
            ));
        }
        return new ProviderRefundResult(
                true,
                "SBX-REF-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
                "Sandbox refund processed"
        );
    }

    public void recordOutcome(String paymentReference, String providerReference, PaymentStatus status, BigDecimal amount, String currency) {
        sandboxStates.put(paymentReference, new SandboxState(providerReference, status, amount, currency));
    }

    private record SandboxState(String providerReference, PaymentStatus status, BigDecimal amount, String currency) {
    }
}
