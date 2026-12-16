package com.eventsphere.eventsphere.promo.repository;

import com.eventsphere.eventsphere.promo.entity.PromoCode;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PromoCodeRepository extends JpaRepository<PromoCode, UUID> {

    List<PromoCode> findByEventIdOrderByCreatedAtDesc(UUID eventId);

    boolean existsByEventIdAndCodeIgnoreCase(UUID eventId, String code);

    Optional<PromoCode> findByEventIdAndCodeIgnoreCase(UUID eventId, String code);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from PromoCode p where p.event.id = :eventId and upper(p.code) = upper(:code)")
    Optional<PromoCode> findByEventIdAndCodeForUpdate(UUID eventId, String code);
}
