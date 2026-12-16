package com.eventsphere.eventsphere.checkin.repository;

import com.eventsphere.eventsphere.checkin.entity.EventStaffAssignment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EventStaffAssignmentRepository extends JpaRepository<EventStaffAssignment, UUID> {

    List<EventStaffAssignment> findByEventId(UUID eventId);

    List<EventStaffAssignment> findByEventIdAndActiveTrue(UUID eventId);

    List<EventStaffAssignment> findByStaffUserIdAndActiveTrue(UUID staffUserId);

    Optional<EventStaffAssignment> findByEventIdAndStaffUserId(UUID eventId, UUID staffUserId);

    boolean existsByEventIdAndStaffUserIdAndActiveTrue(UUID eventId, UUID staffUserId);
}
