package com.eventsphere.eventsphere.interaction.repository;

import com.eventsphere.eventsphere.interaction.entity.EventComment;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EventCommentRepository extends JpaRepository<EventComment, UUID> {

    Page<EventComment> findByEventIdAndParentCommentIsNullOrderByCreatedAtDesc(UUID eventId, Pageable pageable);

    List<EventComment> findByParentCommentIdInOrderByCreatedAtAsc(Collection<UUID> parentIds);

    Optional<EventComment> findByIdAndEventId(UUID id, UUID eventId);

    long countByEventId(UUID eventId);

    @Query("SELECT c.event.id, COUNT(c) FROM EventComment c WHERE c.event.id IN :eventIds GROUP BY c.event.id")
    List<Object[]> countByEventIds(@Param("eventIds") Collection<UUID> eventIds);
}
