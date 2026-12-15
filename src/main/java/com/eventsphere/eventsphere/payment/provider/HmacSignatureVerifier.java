package com.eventsphere.eventsphere.payment.provider;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Map;

/**
 * Constant-time HMAC-SHA256 webhook signature utility shared across payment adapters.
 */
public final class HmacSignatureVerifier {

    private static final String HMAC_SHA256 = "HmacSHA256";

    private HmacSignatureVerifier() {
    }

    public static String signHex(String secret, String payload) {
        try {
            Mac mac = Mac.getInstance(HMAC_SHA256);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), HMAC_SHA256));
            byte[] digest = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Failed to compute HMAC-SHA256 signature", ex);
        }
    }

    public static boolean verifyHexSignature(String secret, String payload, String providedSignature) {
        if (secret == null || secret.isBlank() || payload == null || providedSignature == null || providedSignature.isBlank()) {
            return false;
        }
        String expected = signHex(secret, payload);
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                providedSignature.trim().toLowerCase().getBytes(StandardCharsets.UTF_8)
        );
    }

    public static String findHeaderIgnoreCase(Map<String, String> headers, String... names) {
        if (headers == null || headers.isEmpty()) {
            return null;
        }
        for (String target : names) {
            for (Map.Entry<String, String> entry : headers.entrySet()) {
                if (entry.getKey() != null && entry.getKey().equalsIgnoreCase(target)) {
                    return entry.getValue();
                }
            }
        }
        return null;
    }
}
