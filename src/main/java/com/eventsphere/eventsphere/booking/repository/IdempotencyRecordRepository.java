package com.eventsphere.eventsphere.booking.repository;

import com.eventsphere.eventsphere.booking.entity.IdempotencyRecord;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface IdempotencyRecordRepository extends JpaRepository<IdempotencyRecord, UUID> {

    Optional<IdempotencyRecord> findByUserIdAndScopeAndIdempotencyKey(UUID userId, String scope, String idempotencyKey);

    long deleteByExpiresAtBefore(Instant cutoff);
}
