package com.eventsphere.eventsphere.waitlist.repository;

import com.eventsphere.eventsphere.waitlist.entity.EventWaitlistEntry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EventWaitlistEntryRepository extends JpaRepository<EventWaitlistEntry, UUID> {

    boolean existsByTicketTypeIdAndUserId(UUID ticketTypeId, UUID userId);

    Optional<EventWaitlistEntry> findByTicketTypeIdAndUserId(UUID ticketTypeId, UUID userId);

    List<EventWaitlistEntry> findByUserIdOrderByCreatedAtDesc(UUID userId);

    List<EventWaitlistEntry> findByEventIdOrderByCreatedAtAsc(UUID eventId);

    List<EventWaitlistEntry> findByTicketTypeIdAndNotifiedAtIsNullOrderByCreatedAtAsc(UUID ticketTypeId);

    long countByEventId(UUID eventId);
}
