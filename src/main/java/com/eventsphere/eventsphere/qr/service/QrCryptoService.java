package com.eventsphere.eventsphere.qr.service;

import com.eventsphere.eventsphere.auth.service.TokenCryptoService;
import com.eventsphere.eventsphere.config.AppProperties;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Generates and verifies cryptographically unpredictable, HMAC-signed QR ticket payloads.
 */
@Service
public class QrCryptoService {

    private static final String PREFIX = "EST1";
    private static final String HMAC_SHA256 = "HmacSHA256";
    private static final int NONCE_BYTES = 18;

    private final TokenCryptoService tokenCryptoService;
    private final AppProperties appProperties;
    private final String qrSigningSecretOverride;
    private final SecureRandom secureRandom = new SecureRandom();

    public QrCryptoService(
            TokenCryptoService tokenCryptoService,
            AppProperties appProperties,
            @Value("${app.security.qr-secret:}") String qrSigningSecretOverride
    ) {
        this.tokenCryptoService = tokenCryptoService;
        this.appProperties = appProperties;
        this.qrSigningSecretOverride = qrSigningSecretOverride;
    }

    public String createSignedPayload(String ticketSerial) {
        byte[] nonceBytes = new byte[NONCE_BYTES];
        secureRandom.nextBytes(nonceBytes);
        String nonce = Base64.getUrlEncoder().withoutPadding().encodeToString(nonceBytes);
        String body = PREFIX + "." + ticketSerial + "." + nonce;
        String sig = computeSignature(body);
        return body + "." + sig;
    }

    public boolean isValidSignedPayload(String rawPayload) {
        if (rawPayload == null || rawPayload.isBlank()) {
            return false;
        }
        String[] parts = rawPayload.trim().split("\\.");
        if (parts.length != 4 || !PREFIX.equals(parts[0])) {
            return false;
        }
        String body = parts[0] + "." + parts[1] + "." + parts[2];
        String expectedSig = computeSignature(body);
        return MessageDigest.isEqual(
                expectedSig.getBytes(StandardCharsets.UTF_8),
                parts[3].getBytes(StandardCharsets.UTF_8)
        );
    }

    public String hashPayload(String rawPayload) {
        return tokenCryptoService.sha256Hex(rawPayload.trim());
    }

    private String computeSignature(String body) {
        try {
            byte[] keyBytes = resolveSecretBytes();
            Mac mac = Mac.getInstance(HMAC_SHA256);
            mac.init(new SecretKeySpec(keyBytes, HMAC_SHA256));
            byte[] digest = mac.doFinal(body.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Failed to sign QR ticket payload", ex);
        }
    }

    private byte[] resolveSecretBytes() {
        String rawSecret = (qrSigningSecretOverride != null && !qrSigningSecretOverride.isBlank())
                ? qrSigningSecretOverride
                : appProperties.getSecurity().getJwt().getSecret();
        if (rawSecret == null || rawSecret.isBlank()) {
            throw new IllegalStateException("Signing secret must be configured for QR ticket generation");
        }
        return rawSecret.trim().getBytes(StandardCharsets.UTF_8);
    }
}
