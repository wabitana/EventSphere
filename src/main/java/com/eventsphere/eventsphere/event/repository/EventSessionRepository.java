package com.eventsphere.eventsphere.event.repository;

import com.eventsphere.eventsphere.event.entity.EventSession;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface EventSessionRepository extends JpaRepository<EventSession, UUID> {

    List<EventSession> findByEventIdOrderByStartAtAsc(UUID eventId);
}
