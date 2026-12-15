package com.eventsphere.eventsphere.checkin.service;

import com.eventsphere.eventsphere.checkin.dto.AssignStaffRequest;
import com.eventsphere.eventsphere.checkin.dto.StaffAssignmentResponse;
import com.eventsphere.eventsphere.checkin.entity.EventStaffAssignment;
import com.eventsphere.eventsphere.checkin.repository.EventStaffAssignmentRepository;
import com.eventsphere.eventsphere.common.exception.BadRequestException;
import com.eventsphere.eventsphere.common.exception.ConflictException;
import com.eventsphere.eventsphere.common.exception.ResourceNotFoundException;
import com.eventsphere.eventsphere.event.dto.EventSummaryResponse;
import com.eventsphere.eventsphere.event.entity.Event;
import com.eventsphere.eventsphere.event.mapper.EventMapper;
import com.eventsphere.eventsphere.event.service.EventService;
import com.eventsphere.eventsphere.user.entity.User;
import com.eventsphere.eventsphere.user.entity.UserRole;
import com.eventsphere.eventsphere.user.entity.UserStatus;
import com.eventsphere.eventsphere.user.repository.UserRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Organizer staff provisioning, event-specific assignment, and assigned-event queries.
 */
@Service
public class StaffAssignmentService {

    private final EventStaffAssignmentRepository assignmentRepository;
    private final UserRepository userRepository;
    private final EventService eventService;
    private final EventMapper eventMapper;
    private final PasswordEncoder passwordEncoder;

    public StaffAssignmentService(
            EventStaffAssignmentRepository assignmentRepository,
            UserRepository userRepository,
            EventService eventService,
            EventMapper eventMapper,
            PasswordEncoder passwordEncoder
    ) {
        this.assignmentRepository = assignmentRepository;
        this.userRepository = userRepository;
        this.eventService = eventService;
        this.eventMapper = eventMapper;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public StaffAssignmentResponse assignStaff(UUID organizerId, UUID eventId, AssignStaffRequest request) {
        Event event = eventService.loadOwnedEvent(organizerId, eventId);
        User organizer = userRepository.findById(organizerId)
                .orElseThrow(() -> new ResourceNotFoundException("Organizer not found"));

        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        User staffUser = resolveOrCreateStaffUser(normalizedEmail, request);

        EventStaffAssignment assignment = assignmentRepository
                .findByEventIdAndStaffUserId(eventId, staffUser.getId())
                .orElseGet(EventStaffAssignment::new);

        assignment.setEvent(event);
        assignment.setStaffUser(staffUser);
        assignment.setAssignedBy(organizer);
        assignment.setActive(true);

        return toResponse(assignmentRepository.save(assignment));
    }

    @Transactional(readOnly = true)
    public List<StaffAssignmentResponse> listEventStaff(UUID organizerId, UUID eventId) {
        eventService.loadOwnedEvent(organizerId, eventId);
        return assignmentRepository.findByEventId(eventId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public void revokeStaff(UUID organizerId, UUID eventId, UUID staffUserId) {
        eventService.loadOwnedEvent(organizerId, eventId);
        EventStaffAssignment assignment = assignmentRepository.findByEventIdAndStaffUserId(eventId, staffUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Staff assignment not found"));
        assignment.setActive(false);
        assignmentRepository.save(assignment);
    }

    @Transactional(readOnly = true)
    public List<EventSummaryResponse> listAssignedEvents(UUID actorId, UserRole role) {
        if (role == UserRole.ORGANIZER) {
            return eventService.listOrganizerEvents(actorId, null, Pageable.unpaged()).content();
        }
        return assignmentRepository.findByStaffUserIdAndActiveTrue(actorId).stream()
                .map(EventStaffAssignment::getEvent)
                .map(e -> eventMapper.toSummary(e, e.getOrganizer().getFullName(), null, null))
                .toList();
    }

    private User resolveOrCreateStaffUser(String email, AssignStaffRequest request) {
        Optional<User> existingOpt = userRepository.findByEmailIgnoreCase(email);
        if (existingOpt.isPresent()) {
            User existing = existingOpt.get();
            if (existing.getRole() != UserRole.EVENT_STAFF) {
                throw new ConflictException("User already exists with a non-staff role");
            }
            return existing;
        }

        if (request.fullName() == null || request.fullName().isBlank()
                || request.password() == null || request.password().isBlank()) {
            throw new BadRequestException("Full name and password are required when provisioning a new staff account");
        }

        User created = new User();
        created.setEmail(email);
        created.setFullName(request.fullName().trim());
        created.setPasswordHash(passwordEncoder.encode(request.password()));
        created.setRole(UserRole.EVENT_STAFF);
        created.setStatus(UserStatus.ACTIVE);
        created.setEmailVerified(true);
        created.setEmailVerifiedAt(Instant.now());
        return userRepository.save(created);
    }

    private StaffAssignmentResponse toResponse(EventStaffAssignment assignment) {
        return new StaffAssignmentResponse(
                assignment.getId(),
                assignment.getEvent().getId(),
                assignment.getStaffUser().getId(),
                assignment.getStaffUser().getEmail(),
                assignment.getStaffUser().getFullName(),
                assignment.isActive(),
                assignment.getCreatedAt()
        );
    }
}
