package com.eventsphere.eventsphere.notification.service;

import com.eventsphere.eventsphere.booking.entity.Booking;
import com.eventsphere.eventsphere.booking.entity.BookingStatus;
import com.eventsphere.eventsphere.booking.repository.BookingRepository;
import com.eventsphere.eventsphere.checkin.repository.EventStaffAssignmentRepository;
import com.eventsphere.eventsphere.common.dto.PagedResponse;
import com.eventsphere.eventsphere.common.exception.BadRequestException;
import com.eventsphere.eventsphere.common.exception.ResourceNotFoundException;
import com.eventsphere.eventsphere.config.AppProperties;
import com.eventsphere.eventsphere.event.entity.Event;
import com.eventsphere.eventsphere.event.service.EventService;
import com.eventsphere.eventsphere.notification.dto.BroadcastResponse;
import com.eventsphere.eventsphere.notification.dto.SendBroadcastRequest;
import com.eventsphere.eventsphere.notification.entity.EmailBroadcast;
import com.eventsphere.eventsphere.notification.repository.EmailBroadcastRepository;
import com.eventsphere.eventsphere.ticket.entity.IssuedTicket;
import com.eventsphere.eventsphere.ticket.repository.IssuedTicketRepository;
import com.eventsphere.eventsphere.user.entity.User;
import com.eventsphere.eventsphere.user.entity.UserRole;
import com.eventsphere.eventsphere.user.entity.UserStatus;
import com.eventsphere.eventsphere.user.repository.UserRepository;
import com.eventsphere.eventsphere.waitlist.repository.EventWaitlistEntryRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Allows Super Admins and Event Organizers to dispatch individual or batch email + in-app notifications.
 */
@Service
public class BroadcastNotificationService {

    private final EmailBroadcastRepository broadcastRepository;
    private final UserRepository userRepository;
    private final BookingRepository bookingRepository;
    private final IssuedTicketRepository issuedTicketRepository;
    private final EventWaitlistEntryRepository waitlistRepository;
    private final EventStaffAssignmentRepository staffAssignmentRepository;
    private final EventService eventService;
    private final NotificationService notificationService;
    private final AppProperties appProperties;

    public BroadcastNotificationService(
            EmailBroadcastRepository broadcastRepository,
            UserRepository userRepository,
            BookingRepository bookingRepository,
            IssuedTicketRepository issuedTicketRepository,
            EventWaitlistEntryRepository waitlistRepository,
            EventStaffAssignmentRepository staffAssignmentRepository,
            EventService eventService,
            NotificationService notificationService,
            AppProperties appProperties
    ) {
        this.broadcastRepository = broadcastRepository;
        this.userRepository = userRepository;
        this.bookingRepository = bookingRepository;
        this.issuedTicketRepository = issuedTicketRepository;
        this.waitlistRepository = waitlistRepository;
        this.staffAssignmentRepository = staffAssignmentRepository;
        this.eventService = eventService;
        this.notificationService = notificationService;
        this.appProperties = appProperties;
    }

    @Transactional
    public BroadcastResponse sendAsAdmin(UUID adminId, SendBroadcastRequest req) {
        User sender = loadUser(adminId);
        Map<UUID, User> recipients = new LinkedHashMap<>();
        String targetSummary;

        String mode = req.targetMode().trim().toUpperCase();
        switch (mode) {
            case "USER" -> {
                User target = resolveSingleRecipient(req);
                recipients.put(target.getId(), target);
                targetSummary = "Individual: " + target.getEmail();
            }
            case "USER_IDS", "USERS_BATCH" -> {
                if (req.recipientUserIds() == null || req.recipientUserIds().isEmpty()) {
                    throw new BadRequestException("Select at least one recipient");
                }
                for (User u : userRepository.findAllById(req.recipientUserIds())) {
                    if (u.getStatus() != UserStatus.SUSPENDED) {
                        recipients.put(u.getId(), u);
                    }
                }
                targetSummary = "Selected Batch (" + recipients.size() + " users)";
            }
            case "ROLE" -> {
                String roleStr = req.targetRole() != null ? req.targetRole().trim().toUpperCase() : "ALL_USERS";
                if ("ALL_USERS".equals(roleStr)) {
                    for (User u : userRepository.findAll()) {
                        if (u.getStatus() == UserStatus.ACTIVE) {
                            recipients.put(u.getId(), u);
                        }
                    }
                    targetSummary = "All Active Users (" + recipients.size() + ")";
                } else {
                    UserRole role = UserRole.valueOf(roleStr);
                    for (User u : userRepository.findByRole(role, PageRequest.of(0, 2000))) {
                        if (u.getStatus() == UserStatus.ACTIVE) {
                            recipients.put(u.getId(), u);
                        }
                    }
                    targetSummary = "Role Group: " + role + " (" + recipients.size() + ")";
                }
            }
            default -> throw new BadRequestException("Unsupported admin targetMode: " + mode);
        }

        return dispatch(sender, "SUPER_ADMIN", null, mode, targetSummary, req.subject(), req.body(), recipients);
    }

    @Transactional
    public BroadcastResponse sendAsOrganizer(UUID organizerId, SendBroadcastRequest req) {
        User sender = loadUser(organizerId);
        Map<UUID, User> recipients = new LinkedHashMap<>();
        Event event = null;
        String targetSummary;
        String mode = req.targetMode().trim().toUpperCase();

        switch (mode) {
            case "USER" -> {
                if (req.eventId() != null) {
                    event = eventService.loadOwnedEvent(organizerId, req.eventId());
                }
                User target = resolveSingleRecipient(req);
                recipients.put(target.getId(), target);
                targetSummary = "Individual: " + target.getEmail();
            }
            case "EVENT_ATTENDEES" -> {
                event = requireOwnedEvent(organizerId, req.eventId());
                for (Booking b : bookingRepository.findByEventIdOrderByCreatedAtDesc(event.getId(), PageRequest.of(0, 2000))) {
                    if (b.getStatus() == BookingStatus.CONFIRMED) {
                        recipients.put(b.getAttendee().getId(), b.getAttendee());
                    }
                }
                targetSummary = "Confirmed Attendees: " + event.getTitle();
            }
            case "EVENT_TIER" -> {
                event = requireOwnedEvent(organizerId, req.eventId());
                if (req.ticketTypeId() == null) {
                    throw new BadRequestException("Ticket type ID is required for EVENT_TIER broadcast");
                }
                for (IssuedTicket t : issuedTicketRepository.findByEventIdOrderByIssuedAtAsc(event.getId())) {
                    if (t.getTicketType().getId().equals(req.ticketTypeId())) {
                        recipients.put(t.getAttendee().getId(), t.getAttendee());
                    }
                }
                targetSummary = "Ticket Tier Holders: " + event.getTitle();
            }
            case "EVENT_WAITLIST" -> {
                event = requireOwnedEvent(organizerId, req.eventId());
                waitlistRepository.findByEventIdOrderByCreatedAtAsc(event.getId())
                        .forEach(w -> recipients.put(w.getUser().getId(), w.getUser()));
                targetSummary = "Event Waitlist: " + event.getTitle();
            }
            case "EVENT_STAFF" -> {
                event = requireOwnedEvent(organizerId, req.eventId());
                staffAssignmentRepository.findByEventIdAndActiveTrue(event.getId())
                        .forEach(sa -> recipients.put(sa.getStaffUser().getId(), sa.getStaffUser()));
                targetSummary = "Assigned Event Staff: " + event.getTitle();
            }
            case "USER_IDS", "USERS_BATCH" -> {
                event = requireOwnedEvent(organizerId, req.eventId());
                if (req.recipientUserIds() == null || req.recipientUserIds().isEmpty()) {
                    throw new BadRequestException("Select at least one attendee");
                }
                List<UUID> allowed = req.recipientUserIds();
                for (Booking b : bookingRepository.findByEventIdOrderByCreatedAtDesc(event.getId(), PageRequest.of(0, 2000))) {
                    if (allowed.contains(b.getAttendee().getId())) {
                        recipients.put(b.getAttendee().getId(), b.getAttendee());
                    }
                }
                targetSummary = "Selected Attendees (" + recipients.size() + ") · " + event.getTitle();
            }
            default -> throw new BadRequestException("Unsupported organizer targetMode: " + mode);
        }

        return dispatch(sender, "ORGANIZER", event, mode, targetSummary, req.subject(), req.body(), recipients);
    }

    @Transactional(readOnly = true)
    public PagedResponse<BroadcastResponse> listAdminHistory(Pageable pageable) {
        return PagedResponse.from(broadcastRepository.findAllByOrderByCreatedAtDesc(pageable).map(this::toResponse));
    }

    @Transactional(readOnly = true)
    public PagedResponse<BroadcastResponse> listOrganizerHistory(UUID organizerId, Pageable pageable) {
        return PagedResponse.from(
                broadcastRepository.findBySenderIdOrderByCreatedAtDesc(organizerId, pageable).map(this::toResponse)
        );
    }

    private BroadcastResponse dispatch(
            User sender,
            String senderRole,
            Event event,
            String mode,
            String targetSummary,
            String subject,
            String body,
            Map<UUID, User> recipients
    ) {
        if (recipients.isEmpty()) {
            throw new BadRequestException("No eligible recipients found for the selected target");
        }

        String refType = event != null ? "EVENT" : "SYSTEM";
        UUID refId = event != null ? event.getId() : sender.getId();

        for (User recipient : recipients.values()) {
            notificationService.notifyUser(
                    recipient,
                    "BROADCAST_MESSAGE",
                    subject.trim(),
                    body.trim(),
                    refType,
                    refId
            );
        }

        EmailBroadcast logEntry = new EmailBroadcast();
        logEntry.setSender(sender);
        logEntry.setSenderRole(senderRole);
        logEntry.setEvent(event);
        logEntry.setTargetMode(mode);
        logEntry.setTargetSummary(targetSummary);
        logEntry.setSubject(subject.trim());
        logEntry.setBody(body.trim());
        logEntry.setRecipientCount(recipients.size());
        logEntry.setEmailedCount(appProperties.getMail().isEnabled() ? recipients.size() : 0);

        return toResponse(broadcastRepository.save(logEntry));
    }

    private User resolveSingleRecipient(SendBroadcastRequest req) {
        if (req.recipientUserIds() != null && !req.recipientUserIds().isEmpty()) {
            return loadUser(req.recipientUserIds().get(0));
        }
        if (req.recipientEmail() != null && !req.recipientEmail().isBlank()) {
            return userRepository.findByEmailIgnoreCase(req.recipientEmail().trim())
                    .orElseThrow(() -> new ResourceNotFoundException("User not found with email: " + req.recipientEmail()));
        }
        throw new BadRequestException("Recipient email or user selection is required");
    }

    private Event requireOwnedEvent(UUID organizerId, UUID eventId) {
        if (eventId == null) {
            throw new BadRequestException("Event ID is required for this notification target");
        }
        return eventService.loadOwnedEvent(organizerId, eventId);
    }

    private User loadUser(UUID id) {
        return userRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private BroadcastResponse toResponse(EmailBroadcast b) {
        return new BroadcastResponse(
                b.getId(),
                b.getSender().getFullName(),
                b.getSenderRole(),
                b.getEvent() != null ? b.getEvent().getId() : null,
                b.getTargetMode(),
                b.getTargetSummary(),
                b.getSubject(),
                b.getBody(),
                b.getRecipientCount(),
                b.getEmailedCount(),
                b.getCreatedAt()
        );
    }
}
