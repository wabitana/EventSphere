package com.eventsphere.eventsphere.config;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Base64;

/**
 * Fails fast on startup when running with the {@code prod} profile if critical
 * security or payment configuration is missing or unsafe.
 */
@Component
@Profile("prod")
@RequiredArgsConstructor
public class ProductionConfigValidator implements ApplicationRunner {

    private static final int MIN_JWT_SECRET_BYTES = 32;

    private final AppProperties appProperties;

    @Override
    public void run(ApplicationArguments args) {
        validate();
    }

    public void validate() {
        String jwtSecret = appProperties.getSecurity() != null && appProperties.getSecurity().getJwt() != null
                ? appProperties.getSecurity().getJwt().getSecret()
                : null;

        if (!StringUtils.hasText(jwtSecret)) {
            throw new IllegalStateException(
                    "Production startup aborted: JWT_SECRET (app.security.jwt.secret) must be set.");
        }

        byte[] decodedKey;
        try {
            decodedKey = Base64.getDecoder().decode(jwtSecret.trim());
        } catch (IllegalArgumentException ex) {
            throw new IllegalStateException(
                    "Production startup aborted: JWT_SECRET must be a valid Base64-encoded 256-bit+ key.", ex);
        }

        if (decodedKey.length < MIN_JWT_SECRET_BYTES) {
            throw new IllegalStateException(
                    "Production startup aborted: JWT_SECRET must decode to at least 32 bytes (256 bits).");
        }

        if (appProperties.getPayment() != null
                && appProperties.getPayment().getSandbox() != null
                && appProperties.getPayment().getSandbox().isEnabled()) {
            throw new IllegalStateException(
                    "Production startup aborted: app.payment.sandbox.enabled must be false in prod.");
        }
    }
}
