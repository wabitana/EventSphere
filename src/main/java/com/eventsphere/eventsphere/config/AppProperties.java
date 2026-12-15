package com.eventsphere.eventsphere.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

/**
 * Strongly-typed application properties bound from the {@code app.*} namespace.
 */
@Getter
@Setter
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private String frontendUrl = "http://localhost:5173";
    private Cors cors = new Cors();
    private Mail mail = new Mail();
    private Payment payment = new Payment();
    private Security security = new Security();

    @Getter
    @Setter
    public static class Cors {
        private List<String> allowedOrigins = new ArrayList<>(List.of("http://localhost:5173"));
    }

    @Getter
    @Setter
    public static class Mail {
        private boolean enabled = false;
        private String from = "noreply@eventsphere.example.com";
    }

    @Getter
    @Setter
    public static class Security {
        private Jwt jwt = new Jwt();
        private RateLimit rateLimit = new RateLimit();
        private Lockout lockout = new Lockout();
        private long emailVerificationTtlSeconds = 86400;
        private long passwordResetTtlSeconds = 1800;
    }

    @Getter
    @Setter
    public static class Jwt {
        private String issuer = "eventsphere";
        private String secret = "";
        private long accessExpirationSeconds = 900;
        private long refreshExpirationSeconds = 604800;
    }

    @Getter
    @Setter
    public static class RateLimit {
        private int loginMaxRequests = 10;
        private long loginWindowSeconds = 60;
        private int authActionMaxRequests = 10;
        private long authActionWindowSeconds = 60;
    }

    @Getter
    @Setter
    public static class Lockout {
        private int maxFailedAttempts = 5;
        private long lockDurationMinutes = 15;
    }

    @Getter
    @Setter
    public static class Payment {
        private String callbackBaseUrl = "http://localhost:8080";
        private Sandbox sandbox = new Sandbox();
        private Chapa chapa = new Chapa();
        private Telebirr telebirr = new Telebirr();
    }

    @Getter
    @Setter
    public static class Sandbox {
        private boolean enabled = false;
        private String webhookSecret = "sandbox-webhook-secret-dev-only";
    }

    @Getter
    @Setter
    public static class Chapa {
        private String baseUrl = "https://api.chapa.co/v1";
        private String secretKey = "";
        private String webhookSecret = "";
    }

    @Getter
    @Setter
    public static class Telebirr {
        private String baseUrl = "https://api.telebirr.example.com";
        private String appId = "";
        private String appKey = "";
        private String publicKey = "";
    }
}
