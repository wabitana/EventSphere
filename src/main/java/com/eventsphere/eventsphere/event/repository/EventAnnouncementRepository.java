package com.eventsphere.eventsphere.event.repository;

import com.eventsphere.eventsphere.event.entity.EventAnnouncement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface EventAnnouncementRepository extends JpaRepository<EventAnnouncement, UUID> {

    List<EventAnnouncement> findByEventIdOrderByCreatedAtDesc(UUID eventId);
}
