package com.eventsphere.eventsphere.waitlist.service;

import com.eventsphere.eventsphere.booking.event.BookingCancelledEvent;
import com.eventsphere.eventsphere.booking.repository.BookingRepository;
import com.eventsphere.eventsphere.common.exception.BadRequestException;
import com.eventsphere.eventsphere.common.exception.ConflictException;
import com.eventsphere.eventsphere.common.exception.ResourceNotFoundException;
import com.eventsphere.eventsphere.event.entity.Event;
import com.eventsphere.eventsphere.event.service.EventService;
import com.eventsphere.eventsphere.notification.service.NotificationService;
import com.eventsphere.eventsphere.ticket.entity.TicketType;
import com.eventsphere.eventsphere.ticket.repository.TicketTypeRepository;
import com.eventsphere.eventsphere.user.entity.User;
import com.eventsphere.eventsphere.user.repository.UserRepository;
import com.eventsphere.eventsphere.waitlist.dto.JoinWaitlistRequest;
import com.eventsphere.eventsphere.waitlist.dto.WaitlistEntryResponse;
import com.eventsphere.eventsphere.waitlist.entity.EventWaitlistEntry;
import com.eventsphere.eventsphere.waitlist.repository.EventWaitlistEntryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class WaitlistService {

    private final EventWaitlistEntryRepository waitlistRepository;
    private final TicketTypeRepository ticketTypeRepository;
    private final UserRepository userRepository;
    private final BookingRepository bookingRepository;
    private final EventService eventService;
    private final NotificationService notificationService;

    public WaitlistService(
            EventWaitlistEntryRepository waitlistRepository,
            TicketTypeRepository ticketTypeRepository,
            UserRepository userRepository,
            BookingRepository bookingRepository,
            EventService eventService,
            NotificationService notificationService
    ) {
        this.waitlistRepository = waitlistRepository;
        this.ticketTypeRepository = ticketTypeRepository;
        this.userRepository = userRepository;
        this.bookingRepository = bookingRepository;
        this.eventService = eventService;
        this.notificationService = notificationService;
    }

    @Transactional
    public WaitlistEntryResponse joinWaitlist(UUID userId, JoinWaitlistRequest request) {
        Event event = eventService.loadEvent(request.eventId());
        TicketType tier = ticketTypeRepository.findByIdAndEventId(request.ticketTypeId(), request.eventId())
                .orElseThrow(() -> new ResourceNotFoundException("Ticket tier not found for event"));

        if (tier.getAvailableQuantity() > 0) {
            throw new BadRequestException("Tickets are still available for '" + tier.getName() + "'");
        }

        if (waitlistRepository.existsByTicketTypeIdAndUserId(tier.getId(), userId)) {
            throw new ConflictException("You are already on the waitlist for this ticket tier");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        EventWaitlistEntry entry = new EventWaitlistEntry();
        entry.setEvent(event);
        entry.setTicketType(tier);
        entry.setUser(user);
        return toResponse(waitlistRepository.save(entry));
    }

    @Transactional
    public void leaveWaitlist(UUID userId, UUID ticketTypeId) {
        waitlistRepository.findByTicketTypeIdAndUserId(ticketTypeId, userId)
                .ifPresent(waitlistRepository::delete);
    }

    @Transactional(readOnly = true)
    public List<WaitlistEntryResponse> listMyWaitlist(UUID userId) {
        return waitlistRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<WaitlistEntryResponse> listOrganizerEventWaitlist(UUID organizerId, UUID eventId) {
        eventService.loadOwnedEvent(organizerId, eventId);
        return waitlistRepository.findByEventIdOrderByCreatedAtAsc(eventId).stream()
                .map(this::toResponse)
                .toList();
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onBookingCancelled(BookingCancelledEvent event) {
        bookingRepository.findById(event.bookingId()).ifPresent(booking -> {
            Instant now = Instant.now();
            booking.getItems().forEach(item -> {
                TicketType tier = item.getTicketType();
                List<EventWaitlistEntry> waiting = waitlistRepository
                        .findByTicketTypeIdAndNotifiedAtIsNullOrderByCreatedAtAsc(tier.getId());
                for (EventWaitlistEntry entry : waiting) {
                    entry.setNotifiedAt(now);
                    waitlistRepository.save(entry);
                    notificationService.notifyUser(
                            entry.getUser(),
                            "WAITLIST_TICKETS_AVAILABLE",
                            "Tickets Back in Stock: " + booking.getEvent().getTitle(),
                            "Spots just reopened for '" + tier.getName() + "' at " + booking.getEvent().getTitle() + ".",
                            "EVENT",
                            booking.getEvent().getId()
                    );
                }
            });
        });
    }

    private WaitlistEntryResponse toResponse(EventWaitlistEntry entry) {
        return new WaitlistEntryResponse(
                entry.getId(),
                entry.getEvent().getId(),
                entry.getEvent().getTitle(),
                entry.getTicketType().getId(),
                entry.getTicketType().getName(),
                entry.getUser().getId(),
                entry.getUser().getFullName(),
                entry.getUser().getEmail(),
                entry.getNotifiedAt(),
                entry.getCreatedAt()
        );
    }
}
