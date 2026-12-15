package com.eventsphere.eventsphere.payment.provider;

import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class HmacSignatureVerifierTest {

    @Test
    void verifiesValidHexSignatureAndRejectsMismatch() {
        String secret = "super-secret-webhook-key";
        String body = "{\"tx_ref\":\"PAY-123\",\"status\":\"success\"}";
        String signature = HmacSignatureVerifier.signHex(secret, body);

        assertThat(HmacSignatureVerifier.verifyHexSignature(secret, body, signature)).isTrue();
        assertThat(HmacSignatureVerifier.verifyHexSignature(secret, body, "bad" + signature.substring(3))).isFalse();
        assertThat(HmacSignatureVerifier.findHeaderIgnoreCase(Map.of("x-chapa-signature", signature), "Chapa-Signature"))
                .isNull();
        assertThat(HmacSignatureVerifier.findHeaderIgnoreCase(
                Map.of("x-chapa-signature", signature), "Chapa-Signature", "x-chapa-signature"
        )).isEqualTo(signature);
    }
}
