package com.eventsphere.eventsphere.payment.provider;

import com.eventsphere.eventsphere.common.exception.BadRequestException;
import com.eventsphere.eventsphere.common.exception.BusinessException;
import com.eventsphere.eventsphere.config.AppProperties;
import com.eventsphere.eventsphere.payment.entity.PaymentProviderType;
import com.eventsphere.eventsphere.payment.entity.PaymentStatus;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.Map;

/**
 * Ethiopian Chapa payment gateway adapter using server-to-server verification and HMAC-SHA256 webhooks.
 */
@Slf4j
@Component
public class ChapaPaymentProvider implements PaymentProvider {

    private final AppProperties appProperties;
    private final JsonMapper jsonMapper;
    private final RestClient restClient;

    public ChapaPaymentProvider(AppProperties appProperties, JsonMapper jsonMapper) {
        this.appProperties = appProperties;
        this.jsonMapper = jsonMapper;
        this.restClient = RestClient.builder().build();
    }

    @Override
    public PaymentProviderType providerType() {
        return PaymentProviderType.CHAPA;
    }

    @Override
    public boolean isAvailable() {
        String secretKey = appProperties.getPayment().getChapa().getSecretKey();
        return secretKey != null && !secretKey.isBlank();
    }

    @Override
    public ProviderInitResult initialize(ProviderInitCommand command) {
        AppProperties.Chapa cfg = appProperties.getPayment().getChapa();
        Map<String, Object> body = Map.of(
                "amount", command.amount().stripTrailingZeros().toPlainString(),
                "currency", command.currency(),
                "email", command.customerEmail(),
                "first_name", command.customerName(),
                "tx_ref", command.paymentReference(),
                "callback_url", command.callbackUrl(),
                "return_url", command.returnUrl()
        );

        try {
            String raw = restClient.post()
                    .uri(cfg.getBaseUrl() + "/transaction/initialize")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + cfg.getSecretKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(String.class);

            JsonNode root = jsonMapper.readTree(raw);
            String checkoutUrl = root.path("data").path("checkout_url").asText("");
            if (checkoutUrl.isBlank()) {
                throw new BusinessException(HttpStatus.BAD_GATEWAY, "Chapa initialization did not return a checkout URL");
            }
            return new ProviderInitResult(command.paymentReference(), checkoutUrl, root.path("message").asText("Initialized"));
        } catch (RestClientException ex) {
            log.error("Chapa initialization failed for ref {}: {}", command.paymentReference(), ex.getMessage());
            throw new BusinessException(HttpStatus.BAD_GATEWAY, "Unable to initialize Chapa payment");
        }
    }

    @Override
    public ProviderVerifyResult verify(String paymentReference, String providerReference) {
        AppProperties.Chapa cfg = appProperties.getPayment().getChapa();
        try {
            String raw = restClient.get()
                    .uri(cfg.getBaseUrl() + "/transaction/verify/{txRef}", paymentReference)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + cfg.getSecretKey())
                    .retrieve()
                    .body(String.class);

            JsonNode root = jsonMapper.readTree(raw);
            JsonNode data = root.path("data");
            String statusStr = data.path("status").asText("").toLowerCase();
            BigDecimal amount = data.hasNonNull("amount") ? new BigDecimal(data.get("amount").asText()) : BigDecimal.ZERO;
            String currency = data.path("currency").asText("ETB");
            String ref = data.path("reference").asText(providerReference != null ? providerReference : paymentReference);

            PaymentStatus mapped = switch (statusStr) {
                case "success", "succeeded" -> PaymentStatus.SUCCEEDED;
                case "failed", "cancelled" -> PaymentStatus.FAILED;
                default -> PaymentStatus.PENDING;
            };
            return new ProviderVerifyResult(mapped, ref, amount, currency, root.path("message").asText("Verified"));
        } catch (RestClientException ex) {
            log.error("Chapa verification failed for ref {}: {}", paymentReference, ex.getMessage());
            throw new BusinessException(HttpStatus.BAD_GATEWAY, "Unable to verify Chapa payment");
        }
    }

    @Override
    public boolean verifyWebhookSignature(Map<String, String> headers, String rawBody) {
        String signature = HmacSignatureVerifier.findHeaderIgnoreCase(headers, "Chapa-Signature", "x-chapa-signature");
        return HmacSignatureVerifier.verifyHexSignature(
                appProperties.getPayment().getChapa().getWebhookSecret(),
                rawBody,
                signature
        );
    }

    @Override
    public ProviderWebhookPayload parseWebhook(String rawBody) {
        try {
            JsonNode root = jsonMapper.readTree(rawBody);
            String eventId = root.path("event").asText("") + ":" + root.path("tx_ref").asText("") + ":" + root.path("reference").asText("");
            String paymentReference = root.path("tx_ref").asText("");
            String providerRef = root.path("reference").asText("");
            String status = root.path("status").asText("");
            BigDecimal amount = root.hasNonNull("amount") ? new BigDecimal(root.get("amount").asText()) : BigDecimal.ZERO;
            String currency = root.path("currency").asText("ETB");

            if (paymentReference.isBlank()) {
                throw new BadRequestException("Chapa webhook missing tx_ref");
            }
            return new ProviderWebhookPayload(eventId, paymentReference, providerRef, status, amount, currency);
        } catch (BadRequestException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BadRequestException("Malformed Chapa webhook payload");
        }
    }

    @Override
    public ProviderRefundResult refund(ProviderRefundCommand command) {
        AppProperties.Chapa cfg = appProperties.getPayment().getChapa();
        try {
            String raw = restClient.post()
                    .uri(cfg.getBaseUrl() + "/transaction/refund/{txRef}", command.paymentReference())
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + cfg.getSecretKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "amount", command.refundAmount().stripTrailingZeros().toPlainString(),
                            "reason", command.reason() != null ? command.reason() : "Booking refund"
                    ))
                    .retrieve()
                    .body(String.class);

            JsonNode root = jsonMapper.readTree(raw);
            boolean ok = "success".equalsIgnoreCase(root.path("status").asText(""));
            return new ProviderRefundResult(ok, command.paymentReference(), root.path("message").asText("Refund requested"));
        } catch (RestClientException ex) {
            log.error("Chapa refund failed for ref {}: {}", command.paymentReference(), ex.getMessage());
            throw new BusinessException(HttpStatus.BAD_GATEWAY, "Unable to process Chapa refund");
        }
    }
}
