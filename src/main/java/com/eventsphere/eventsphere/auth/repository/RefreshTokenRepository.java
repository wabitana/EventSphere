package com.eventsphere.eventsphere.auth.repository;

import com.eventsphere.eventsphere.auth.entity.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, UUID> {

    Optional<RefreshToken> findByTokenHash(String tokenHash);

    List<RefreshToken> findByUserIdAndRevokedAtIsNullAndExpiresAtAfterOrderByCreatedAtDesc(UUID userId, Instant now);

    @Modifying
    @Query("update RefreshToken rt set rt.revokedAt = :revokedAt where rt.familyId = :familyId and rt.revokedAt is null")
    int revokeFamily(UUID familyId, Instant revokedAt);

    @Modifying
    @Query("update RefreshToken rt set rt.revokedAt = :revokedAt where rt.user.id = :userId and rt.revokedAt is null")
    int revokeAllForUser(UUID userId, Instant revokedAt);

    long deleteByExpiresAtBefore(Instant cutoff);
}
