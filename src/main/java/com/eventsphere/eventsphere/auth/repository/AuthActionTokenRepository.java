package com.eventsphere.eventsphere.auth.repository;

import com.eventsphere.eventsphere.auth.entity.AuthActionToken;
import com.eventsphere.eventsphere.auth.entity.AuthActionTokenType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface AuthActionTokenRepository extends JpaRepository<AuthActionToken, UUID> {

    Optional<AuthActionToken> findByTokenHashAndTokenType(String tokenHash, AuthActionTokenType tokenType);

    @Modifying
    @Query("update AuthActionToken t set t.usedAt = :usedAt where t.user.id = :userId and t.tokenType = :tokenType and t.usedAt is null")
    int invalidateActiveTokens(UUID userId, AuthActionTokenType tokenType, Instant usedAt);
}
