package com.eventsphere.eventsphere.user.repository;

import com.eventsphere.eventsphere.user.entity.OrganizerApprovalStatus;
import com.eventsphere.eventsphere.user.entity.OrganizerProfile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrganizerProfileRepository extends JpaRepository<OrganizerProfile, UUID> {

    Optional<OrganizerProfile> findByUserId(UUID userId);

    List<OrganizerProfile> findByUserIdIn(Collection<UUID> userIds);

    Page<OrganizerProfile> findByApprovalStatus(OrganizerApprovalStatus approvalStatus, Pageable pageable);
}
