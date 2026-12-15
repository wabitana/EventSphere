package com.eventsphere.eventsphere.auth.service;

import com.eventsphere.eventsphere.auth.repository.RefreshTokenRepository;
import com.eventsphere.eventsphere.config.AppProperties;
import com.eventsphere.eventsphere.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/**
 * Isolates security state mutations in independent transactions so lockout counters
 * and token family revocations persist even when the caller rejects the request with an exception.
 */
@Service
public class AuthSecurityStateService {

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final AppProperties appProperties;

    public AuthSecurityStateService(
            UserRepository userRepository,
            RefreshTokenRepository refreshTokenRepository,
            AppProperties appProperties
    ) {
        this.userRepository = userRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.appProperties = appProperties;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordFailedLogin(UUID userId, Instant now) {
        userRepository.findById(userId).ifPresent(user -> {
            int attempts = user.getFailedLoginAttempts() + 1;
            user.setFailedLoginAttempts(attempts);
            AppProperties.Lockout lockout = appProperties.getSecurity().getLockout();
            if (attempts >= lockout.getMaxFailedAttempts()) {
                user.setLockedUntil(now.plusSeconds(lockout.getLockDurationMinutes() * 60));
            }
            userRepository.save(user);
        });
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void revokeRefreshTokenFamily(UUID familyId, Instant now) {
        refreshTokenRepository.revokeFamily(familyId, now);
    }
}
