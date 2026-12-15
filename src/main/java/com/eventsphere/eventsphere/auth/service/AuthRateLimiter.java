package com.eventsphere.eventsphere.auth.service;

import com.eventsphere.eventsphere.common.exception.TooManyRequestsException;
import com.eventsphere.eventsphere.config.AppProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory sliding-window rate limiter protecting login and sensitive authentication endpoints.
 */
@Component
public class AuthRateLimiter {

    private static final int MAX_BUCKETS = 20_000;

    private final AppProperties appProperties;
    private final Clock clock;
    private final Map<String, Deque<Instant>> requestWindows = new ConcurrentHashMap<>();

    @Autowired
    public AuthRateLimiter(AppProperties appProperties) {
        this(appProperties, Clock.systemUTC());
    }

    AuthRateLimiter(AppProperties appProperties, Clock clock) {
        this.appProperties = appProperties;
        this.clock = clock;
    }

    public void checkLoginAllowed(String clientIp, String email) {
        AppProperties.RateLimit rateLimit = appProperties.getSecurity().getRateLimit();
        String normalizedEmail = email == null ? "unknown" : email.trim().toLowerCase();
        checkKey("login:ip:" + safeIp(clientIp), rateLimit.getLoginMaxRequests(), rateLimit.getLoginWindowSeconds());
        checkKey("login:acct:" + normalizedEmail, rateLimit.getLoginMaxRequests(), rateLimit.getLoginWindowSeconds());
    }

    public void checkAuthActionAllowed(String action, String clientIp) {
        AppProperties.RateLimit rateLimit = appProperties.getSecurity().getRateLimit();
        checkKey(action + ":ip:" + safeIp(clientIp),
                rateLimit.getAuthActionMaxRequests(),
                rateLimit.getAuthActionWindowSeconds());
    }

    private void checkKey(String key, int maxRequests, long windowSeconds) {
        if (requestWindows.size() > MAX_BUCKETS) {
            evictExpired(windowSeconds);
        }

        Instant now = clock.instant();
        Instant cutoff = now.minusSeconds(windowSeconds);
        Deque<Instant> timestamps = requestWindows.computeIfAbsent(key, ignored -> new ArrayDeque<>());

        synchronized (timestamps) {
            while (!timestamps.isEmpty() && !timestamps.peekFirst().isAfter(cutoff)) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= maxRequests) {
                throw new TooManyRequestsException("Too many authentication attempts. Please try again shortly.");
            }
            timestamps.addLast(now);
        }
    }

    private void evictExpired(long windowSeconds) {
        Instant cutoff = clock.instant().minusSeconds(windowSeconds);
        requestWindows.entrySet().removeIf(entry -> {
            Deque<Instant> deque = entry.getValue();
            synchronized (deque) {
                while (!deque.isEmpty() && !deque.peekFirst().isAfter(cutoff)) {
                    deque.pollFirst();
                }
                return deque.isEmpty();
            }
        });
    }

    private String safeIp(String clientIp) {
        return (clientIp == null || clientIp.isBlank()) ? "unknown" : clientIp.trim();
    }
}
