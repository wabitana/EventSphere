package com.eventsphere.eventsphere.venue.repository;

import com.eventsphere.eventsphere.venue.entity.Venue;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface VenueRepository extends JpaRepository<Venue, UUID> {

    Page<Venue> findByCityIgnoreCase(String city, Pageable pageable);

    Page<Venue> findByCreatedById(UUID createdById, Pageable pageable);
}
