package com.eventsphere.eventsphere.qr.service;

import com.eventsphere.eventsphere.auth.service.TokenCryptoService;
import com.eventsphere.eventsphere.config.AppProperties;
import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

class QrServicesTest {

    @Test
    void signsVerifiesAndRendersQrPng() {
        AppProperties props = new AppProperties();
        props.getSecurity().getJwt().setSecret(
                Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes())
        );

        QrCryptoService crypto = new QrCryptoService(new TokenCryptoService(), props, "");
        String payload1 = crypto.createSignedPayload("ES-TKT-0001");
        String payload2 = crypto.createSignedPayload("ES-TKT-0001");

        assertThat(payload1).isNotEqualTo(payload2);
        assertThat(crypto.isValidSignedPayload(payload1)).isTrue();
        assertThat(crypto.isValidSignedPayload(payload1 + "tamper")).isFalse();
        assertThat(crypto.isValidSignedPayload("forged.payload")).isFalse();

        QrCodeImageService imageService = new QrCodeImageService();
        byte[] png = imageService.renderPng(payload1);
        assertThat(png.length).isGreaterThan(100);
        // PNG magic bytes: 89 50 4E 47
        assertThat(png[0]).isEqualTo((byte) 0x89);
        assertThat(png[1]).isEqualTo((byte) 0x50);
        assertThat(png[2]).isEqualTo((byte) 0x4E);
        assertThat(png[3]).isEqualTo((byte) 0x47);
    }
}
