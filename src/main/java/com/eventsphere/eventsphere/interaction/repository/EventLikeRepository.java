package com.eventsphere.eventsphere.interaction.repository;

import com.eventsphere.eventsphere.interaction.entity.EventLike;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EventLikeRepository extends JpaRepository<EventLike, UUID> {

    boolean existsByUserIdAndEventId(UUID userId, UUID eventId);

    Optional<EventLike> findByUserIdAndEventId(UUID userId, UUID eventId);

    long countByEventId(UUID eventId);

    @Query("SELECT l.event.id, COUNT(l) FROM EventLike l WHERE l.event.id IN :eventIds GROUP BY l.event.id")
    List<Object[]> countByEventIds(@Param("eventIds") Collection<UUID> eventIds);

    @Query("SELECT l.event.id FROM EventLike l WHERE l.user.id = :userId AND l.event.id IN :eventIds")
    List<UUID> findLikedEventIds(@Param("userId") UUID userId, @Param("eventIds") Collection<UUID> eventIds);
}
