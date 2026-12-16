package com.eventsphere.eventsphere.enterprise.repository;

import com.eventsphere.eventsphere.enterprise.entity.EventResource;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EventResourceRepository extends JpaRepository<EventResource, UUID> {

    List<EventResource> findByEventIdOrderByCreatedAtDesc(UUID eventId);

    Optional<EventResource> findByIdAndEventId(UUID id, UUID eventId);
}
