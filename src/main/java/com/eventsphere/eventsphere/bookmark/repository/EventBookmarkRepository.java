package com.eventsphere.eventsphere.bookmark.repository;

import com.eventsphere.eventsphere.bookmark.entity.EventBookmark;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EventBookmarkRepository extends JpaRepository<EventBookmark, UUID> {

    boolean existsByUserIdAndEventId(UUID userId, UUID eventId);

    Optional<EventBookmark> findByUserIdAndEventId(UUID userId, UUID eventId);

    Page<EventBookmark> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);

    List<EventBookmark> findByUserId(UUID userId);

    long countByEventId(UUID eventId);

    @Query("SELECT b.event.id, COUNT(b) FROM EventBookmark b WHERE b.event.id IN :eventIds GROUP BY b.event.id")
    List<Object[]> countByEventIds(@Param("eventIds") Collection<UUID> eventIds);

    @Query("SELECT b.event.id FROM EventBookmark b WHERE b.user.id = :userId AND b.event.id IN :eventIds")
    List<UUID> findBookmarkedEventIds(@Param("userId") UUID userId, @Param("eventIds") Collection<UUID> eventIds);
}
