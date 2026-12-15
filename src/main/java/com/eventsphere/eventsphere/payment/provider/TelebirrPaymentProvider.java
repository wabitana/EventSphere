package com.eventsphere.eventsphere.payment.provider;

import com.eventsphere.eventsphere.common.exception.BadRequestException;
import com.eventsphere.eventsphere.common.exception.BusinessException;
import com.eventsphere.eventsphere.config.AppProperties;
import com.eventsphere.eventsphere.payment.entity.PaymentProviderType;
import com.eventsphere.eventsphere.payment.entity.PaymentStatus;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.Map;

/**
 * Ethiopian Telebirr payment gateway adapter using RSA webhook signature verification
 * and server-side transaction verification.
 */
@Slf4j
@Component
public class TelebirrPaymentProvider implements PaymentProvider {

    private final AppProperties appProperties;
    private final JsonMapper jsonMapper;
    private final RestClient restClient;

    public TelebirrPaymentProvider(AppProperties appProperties, JsonMapper jsonMapper) {
        this.appProperties = appProperties;
        this.jsonMapper = jsonMapper;
        this.restClient = RestClient.builder().build();
    }

    @Override
    public PaymentProviderType providerType() {
        return PaymentProviderType.TELEBIRR;
    }

    @Override
    public boolean isAvailable() {
        AppProperties.Telebirr cfg = appProperties.getPayment().getTelebirr();
        return cfg.getAppId() != null && !cfg.getAppId().isBlank()
                && cfg.getAppKey() != null && !cfg.getAppKey().isBlank();
    }

    @Override
    public ProviderInitResult initialize(ProviderInitCommand command) {
        AppProperties.Telebirr cfg = appProperties.getPayment().getTelebirr();
        Map<String, Object> body = Map.of(
                "appId", cfg.getAppId(),
                "merchOrderId", command.paymentReference(),
                "title", "EventSphere Booking " + command.bookingReference(),
                "totalAmount", command.amount().stripTrailingZeros().toPlainString(),
                "transCurrency", command.currency(),
                "notifyUrl", command.callbackUrl(),
                "redirectUrl", command.returnUrl()
        );

        try {
            String raw = restClient.post()
                    .uri(cfg.getBaseUrl() + "/payment/v1/createOrder")
                    .header("X-APP-Key", cfg.getAppKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(String.class);

            JsonNode root = jsonMapper.readTree(raw);
            String checkoutUrl = root.path("data").path("toPayUrl").asText("");
            String prepayId = root.path("data").path("prepayId").asText(command.paymentReference());
            if (checkoutUrl.isBlank()) {
                throw new BusinessException(HttpStatus.BAD_GATEWAY, "Telebirr did not return a checkout URL");
            }
            return new ProviderInitResult(prepayId, checkoutUrl, root.path("msg").asText("Initialized"));
        } catch (RestClientException ex) {
            log.error("Telebirr initialization failed for ref {}: {}", command.paymentReference(), ex.getMessage());
            throw new BusinessException(HttpStatus.BAD_GATEWAY, "Unable to initialize Telebirr payment");
        }
    }

    @Override
    public ProviderVerifyResult verify(String paymentReference, String providerReference) {
        AppProperties.Telebirr cfg = appProperties.getPayment().getTelebirr();
        try {
            String raw = restClient.post()
                    .uri(cfg.getBaseUrl() + "/payment/v1/queryOrder")
                    .header("X-APP-Key", cfg.getAppKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("appId", cfg.getAppId(), "merchOrderId", paymentReference))
                    .retrieve()
                    .body(String.class);

            JsonNode root = jsonMapper.readTree(raw);
            JsonNode data = root.path("data");
            String tradeStatus = data.path("tradeStatus").asText("").toUpperCase();
            BigDecimal amount = data.hasNonNull("totalAmount")
                    ? new BigDecimal(data.get("totalAmount").asText())
                    : BigDecimal.ZERO;
            String currency = data.path("transCurrency").asText("ETB");
            String ref = data.path("paymentOrderId").asText(providerReference != null ? providerReference : paymentReference);

            PaymentStatus mapped = switch (tradeStatus) {
                case "PAY_SUCCESS", "COMPLETED", "SUCCESS" -> PaymentStatus.SUCCEEDED;
                case "PAY_FAILED", "CLOSED", "EXPIRED" -> PaymentStatus.FAILED;
                default -> PaymentStatus.PENDING;
            };
            return new ProviderVerifyResult(mapped, ref, amount, currency, root.path("msg").asText("Verified"));
        } catch (RestClientException ex) {
            log.error("Telebirr verification failed for ref {}: {}", paymentReference, ex.getMessage());
            throw new BusinessException(HttpStatus.BAD_GATEWAY, "Unable to verify Telebirr payment");
        }
    }

    @Override
    public boolean verifyWebhookSignature(Map<String, String> headers, String rawBody) {
        String encodedSig = HmacSignatureVerifier.findHeaderIgnoreCase(headers, "X-Telebirr-Signature");
        String publicKeyPem = appProperties.getPayment().getTelebirr().getPublicKey();
        if (encodedSig == null || encodedSig.isBlank() || publicKeyPem == null || publicKeyPem.isBlank() || rawBody == null) {
            return false;
        }
        try {
            String cleanedKey = publicKeyPem
                    .replace("-----BEGIN PUBLIC KEY-----", "")
                    .replace("-----END PUBLIC KEY-----", "")
                    .replaceAll("\\s+", "");
            byte[] keyBytes = Base64.getDecoder().decode(cleanedKey);
            PublicKey publicKey = KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(keyBytes));

            Signature verifier = Signature.getInstance("SHA256withRSA");
            verifier.initVerify(publicKey);
            verifier.update(rawBody.getBytes(StandardCharsets.UTF_8));
            return verifier.verify(Base64.getDecoder().decode(encodedSig.trim()));
        } catch (Exception ex) {
            return false;
        }
    }

    @Override
    public ProviderWebhookPayload parseWebhook(String rawBody) {
        try {
            JsonNode root = jsonMapper.readTree(rawBody);
            String paymentReference = root.path("merchOrderId").asText("");
            String providerRef = root.path("paymentOrderId").asText("");
            String status = root.path("tradeStatus").asText("");
            String eventId = paymentReference + ":" + providerRef + ":" + status;
            BigDecimal amount = root.hasNonNull("totalAmount")
                    ? new BigDecimal(root.get("totalAmount").asText())
                    : BigDecimal.ZERO;
            String currency = root.path("transCurrency").asText("ETB");

            if (paymentReference.isBlank()) {
                throw new BadRequestException("Telebirr webhook missing merchOrderId");
            }
            return new ProviderWebhookPayload(eventId, paymentReference, providerRef, status, amount, currency);
        } catch (BadRequestException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BadRequestException("Malformed Telebirr webhook payload");
        }
    }

    @Override
    public ProviderRefundResult refund(ProviderRefundCommand command) {
        AppProperties.Telebirr cfg = appProperties.getPayment().getTelebirr();
        try {
            String raw = restClient.post()
                    .uri(cfg.getBaseUrl() + "/payment/v1/refundOrder")
                    .header("X-APP-Key", cfg.getAppKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of(
                            "appId", cfg.getAppId(),
                            "merchOrderId", command.paymentReference(),
                            "refundAmount", command.refundAmount().stripTrailingZeros().toPlainString(),
                            "refundReason", command.reason() != null ? command.reason() : "Booking refund"
                    ))
                    .retrieve()
                    .body(String.class);

            JsonNode root = jsonMapper.readTree(raw);
            boolean ok = "0".equals(root.path("code").asText("")) || "SUCCESS".equalsIgnoreCase(root.path("msg").asText(""));
            return new ProviderRefundResult(ok, command.paymentReference(), root.path("msg").asText("Refund requested"));
        } catch (RestClientException ex) {
            log.error("Telebirr refund failed for ref {}: {}", command.paymentReference(), ex.getMessage());
            throw new BusinessException(HttpStatus.BAD_GATEWAY, "Unable to process Telebirr refund");
        }
    }
}
