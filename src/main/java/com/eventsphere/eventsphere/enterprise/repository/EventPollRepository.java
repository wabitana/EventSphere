package com.eventsphere.eventsphere.enterprise.repository;

import com.eventsphere.eventsphere.enterprise.entity.EventPoll;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EventPollRepository extends JpaRepository<EventPoll, UUID> {

    List<EventPoll> findByEventIdOrderByCreatedAtDesc(UUID eventId);

    Optional<EventPoll> findByIdAndEventId(UUID id, UUID eventId);
}
