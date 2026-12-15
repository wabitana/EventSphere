package com.eventsphere.eventsphere.review.repository;

import com.eventsphere.eventsphere.review.entity.Review;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;
import java.util.UUID;

public interface ReviewRepository extends JpaRepository<Review, UUID> {

    Page<Review> findByEventIdOrderByCreatedAtDesc(UUID eventId, Pageable pageable);

    Page<Review> findByAttendeeIdOrderByCreatedAtDesc(UUID attendeeId, Pageable pageable);

    Optional<Review> findByEventIdAndAttendeeId(UUID eventId, UUID attendeeId);

    @Query("select coalesce(avg(r.rating), 0) from Review r where r.event.id = :eventId")
    Double findAverageRatingByEventId(UUID eventId);
}
