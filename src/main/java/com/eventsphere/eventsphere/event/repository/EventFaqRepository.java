package com.eventsphere.eventsphere.event.repository;

import com.eventsphere.eventsphere.event.entity.EventFaq;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface EventFaqRepository extends JpaRepository<EventFaq, UUID> {

    List<EventFaq> findByEventIdOrderBySortOrderAscCreatedAtAsc(UUID eventId);
}
