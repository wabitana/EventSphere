package com.eventsphere.eventsphere.enterprise.repository;

import com.eventsphere.eventsphere.enterprise.entity.EventSponsor;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EventSponsorRepository extends JpaRepository<EventSponsor, UUID> {

    List<EventSponsor> findByEventIdOrderBySortOrderAscCreatedAtAsc(UUID eventId);

    Optional<EventSponsor> findByIdAndEventId(UUID id, UUID eventId);
}
