package com.eventsphere.eventsphere.payout.repository;

import com.eventsphere.eventsphere.payout.entity.OrganizerPayoutRequest;
import com.eventsphere.eventsphere.payout.entity.PayoutStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.UUID;

public interface OrganizerPayoutRequestRepository extends JpaRepository<OrganizerPayoutRequest, UUID> {

    Page<OrganizerPayoutRequest> findByOrganizerIdOrderByCreatedAtDesc(UUID organizerId, Pageable pageable);

    Page<OrganizerPayoutRequest> findByStatusOrderByCreatedAtDesc(PayoutStatus status, Pageable pageable);

    Page<OrganizerPayoutRequest> findAllByOrderByCreatedAtDesc(Pageable pageable);

    @Query("SELECT COALESCE(SUM(p.amount), 0) FROM OrganizerPayoutRequest p WHERE p.organizer.id = :organizerId AND p.status IN :statuses")
    BigDecimal sumAmountByOrganizerAndStatuses(
            @Param("organizerId") UUID organizerId,
            @Param("statuses") Collection<PayoutStatus> statuses
    );
}
