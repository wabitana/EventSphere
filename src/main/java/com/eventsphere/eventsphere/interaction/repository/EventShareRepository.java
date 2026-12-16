package com.eventsphere.eventsphere.interaction.repository;

import com.eventsphere.eventsphere.interaction.entity.EventShare;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface EventShareRepository extends JpaRepository<EventShare, UUID> {

    long countByEventId(UUID eventId);

    @Query("SELECT s.event.id, COUNT(s) FROM EventShare s WHERE s.event.id IN :eventIds GROUP BY s.event.id")
    List<Object[]> countByEventIds(@Param("eventIds") Collection<UUID> eventIds);
}
