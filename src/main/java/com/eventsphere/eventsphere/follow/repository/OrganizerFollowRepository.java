package com.eventsphere.eventsphere.follow.repository;

import com.eventsphere.eventsphere.follow.entity.OrganizerFollow;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrganizerFollowRepository extends JpaRepository<OrganizerFollow, UUID> {

    boolean existsByFollowerIdAndOrganizerId(UUID followerId, UUID organizerId);

    Optional<OrganizerFollow> findByFollowerIdAndOrganizerId(UUID followerId, UUID organizerId);

    long countByOrganizerId(UUID organizerId);

    List<OrganizerFollow> findByFollowerIdOrderByCreatedAtDesc(UUID followerId);

    List<OrganizerFollow> findByOrganizerId(UUID organizerId);
}
