package com.eventsphere.eventsphere.enterprise.repository;

import com.eventsphere.eventsphere.enterprise.entity.EventNetworkingProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EventNetworkingProfileRepository extends JpaRepository<EventNetworkingProfile, UUID> {

    List<EventNetworkingProfile> findByEventIdAndVisibleTrueOrderByCreatedAtDesc(UUID eventId);

    Optional<EventNetworkingProfile> findByEventIdAndUserId(UUID eventId, UUID userId);
}
