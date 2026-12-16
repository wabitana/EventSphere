package com.eventsphere.eventsphere.event.service;

import com.eventsphere.eventsphere.booking.entity.Booking;
import com.eventsphere.eventsphere.booking.entity.BookingStatus;
import com.eventsphere.eventsphere.booking.repository.BookingRepository;
import com.eventsphere.eventsphere.common.exception.BadRequestException;
import com.eventsphere.eventsphere.common.exception.ResourceNotFoundException;
import com.eventsphere.eventsphere.common.util.SlugUtils;
import com.eventsphere.eventsphere.event.dto.EventAnnouncementRequest;
import com.eventsphere.eventsphere.event.dto.EventAnnouncementResponse;
import com.eventsphere.eventsphere.event.dto.EventDetailResponse;
import com.eventsphere.eventsphere.event.dto.EventFaqRequest;
import com.eventsphere.eventsphere.event.dto.EventFaqResponse;
import com.eventsphere.eventsphere.event.dto.EventSessionRequest;
import com.eventsphere.eventsphere.event.dto.EventSessionResponse;
import com.eventsphere.eventsphere.event.entity.Event;
import com.eventsphere.eventsphere.event.entity.EventAnnouncement;
import com.eventsphere.eventsphere.event.entity.EventFaq;
import com.eventsphere.eventsphere.event.entity.EventSession;
import com.eventsphere.eventsphere.event.entity.EventStatus;
import com.eventsphere.eventsphere.event.repository.EventAnnouncementRepository;
import com.eventsphere.eventsphere.event.repository.EventFaqRepository;
import com.eventsphere.eventsphere.event.repository.EventRepository;
import com.eventsphere.eventsphere.event.repository.EventSessionRepository;
import com.eventsphere.eventsphere.notification.service.NotificationService;
import com.eventsphere.eventsphere.ticket.entity.TicketType;
import com.eventsphere.eventsphere.ticket.repository.TicketTypeRepository;
import com.eventsphere.eventsphere.user.entity.User;
import com.eventsphere.eventsphere.user.repository.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Provides event agenda sessions, FAQs, organizer announcements, RFC 5545 calendar export,
 * and 1-click event template cloning.
 */
@Service
public class EventExtrasService {

    private static final DateTimeFormatter ICS_FORMAT =
            DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC);

    private final EventService eventService;
    private final EventRepository eventRepository;
    private final EventSessionRepository sessionRepository;
    private final EventFaqRepository faqRepository;
    private final EventAnnouncementRepository announcementRepository;
    private final TicketTypeRepository ticketTypeRepository;
    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;

    public EventExtrasService(
            EventService eventService,
            EventRepository eventRepository,
            EventSessionRepository sessionRepository,
            EventFaqRepository faqRepository,
            EventAnnouncementRepository announcementRepository,
            TicketTypeRepository ticketTypeRepository,
            BookingRepository bookingRepository,
            UserRepository userRepository,
            NotificationService notificationService
    ) {
        this.eventService = eventService;
        this.eventRepository = eventRepository;
        this.sessionRepository = sessionRepository;
        this.faqRepository = faqRepository;
        this.announcementRepository = announcementRepository;
        this.ticketTypeRepository = ticketTypeRepository;
        this.bookingRepository = bookingRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
    }

    @Transactional(readOnly = true)
    public List<EventSessionResponse> listSessions(UUID eventId) {
        eventService.loadEvent(eventId);
        return sessionRepository.findByEventIdOrderByStartAtAsc(eventId).stream()
                .map(this::toSessionResponse)
                .toList();
    }

    @Transactional
    public EventSessionResponse addSession(UUID organizerId, UUID eventId, EventSessionRequest request) {
        Event event = eventService.loadOwnedEvent(organizerId, eventId);
        if (!request.endAt().isAfter(request.startAt())) {
            throw new BadRequestException("Session end time must be after start time");
        }
        EventSession session = new EventSession();
        session.setEvent(event);
        session.setTitle(request.title().trim());
        session.setSpeakerName(trimToNull(request.speakerName()));
        session.setRoomOrStage(trimToNull(request.roomOrStage()));
        session.setDescription(trimToNull(request.description()));
        session.setStartAt(request.startAt());
        session.setEndAt(request.endAt());
        return toSessionResponse(sessionRepository.save(session));
    }

    @Transactional
    public void deleteSession(UUID organizerId, UUID eventId, UUID sessionId) {
        eventService.loadOwnedEvent(organizerId, eventId);
        EventSession session = sessionRepository.findById(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("Session not found"));
        if (!session.getEvent().getId().equals(eventId)) {
            throw new BadRequestException("Session does not belong to this event");
        }
        sessionRepository.delete(session);
    }

    @Transactional(readOnly = true)
    public List<EventFaqResponse> listFaqs(UUID eventId) {
        eventService.loadEvent(eventId);
        return faqRepository.findByEventIdOrderBySortOrderAscCreatedAtAsc(eventId).stream()
                .map(this::toFaqResponse)
                .toList();
    }

    @Transactional
    public EventFaqResponse addFaq(UUID organizerId, UUID eventId, EventFaqRequest request) {
        Event event = eventService.loadOwnedEvent(organizerId, eventId);
        EventFaq faq = new EventFaq();
        faq.setEvent(event);
        faq.setQuestion(request.question().trim());
        faq.setAnswer(request.answer().trim());
        faq.setSortOrder(request.sortOrder());
        return toFaqResponse(faqRepository.save(faq));
    }

    @Transactional
    public void deleteFaq(UUID organizerId, UUID eventId, UUID faqId) {
        eventService.loadOwnedEvent(organizerId, eventId);
        EventFaq faq = faqRepository.findById(faqId)
                .orElseThrow(() -> new ResourceNotFoundException("FAQ not found"));
        if (!faq.getEvent().getId().equals(eventId)) {
            throw new BadRequestException("FAQ does not belong to this event");
        }
        faqRepository.delete(faq);
    }

    @Transactional(readOnly = true)
    public List<EventAnnouncementResponse> listAnnouncements(UUID eventId) {
        eventService.loadEvent(eventId);
        return announcementRepository.findByEventIdOrderByCreatedAtDesc(eventId).stream()
                .map(this::toAnnouncementResponse)
                .toList();
    }

    @Transactional
    public EventAnnouncementResponse postAnnouncement(UUID organizerId, UUID eventId, EventAnnouncementRequest request) {
        Event event = eventService.loadOwnedEvent(organizerId, eventId);
        User author = userRepository.findById(organizerId)
                .orElseThrow(() -> new ResourceNotFoundException("Organizer user not found"));

        EventAnnouncement announcement = new EventAnnouncement();
        announcement.setEvent(event);
        announcement.setAuthor(author);
        announcement.setTitle(request.title().trim());
        announcement.setMessage(request.message().trim());
        EventAnnouncement saved = announcementRepository.save(announcement);

        Set<UUID> notifiedUsers = new HashSet<>();
        for (Booking booking : bookingRepository.findByEventIdOrderByCreatedAtDesc(eventId, PageRequest.of(0, 500))) {
            if (booking.getStatus() == BookingStatus.CONFIRMED && notifiedUsers.add(booking.getAttendee().getId())) {
                notificationService.notifyUser(
                        booking.getAttendee(),
                        "EVENT_ANNOUNCEMENT",
                        "Update for " + event.getTitle() + ": " + saved.getTitle(),
                        saved.getMessage(),
                        "EVENT",
                        event.getId()
                );
            }
        }

        return toAnnouncementResponse(saved);
    }

    @Transactional(readOnly = true)
    public IcsCalendarResult buildCalendarIcs(UUID eventId) {
        Event event = eventService.loadEvent(eventId);
        String location = event.getVenue().getName() + ", " + event.getVenue().getCity() + ", " + event.getVenue().getCountry();
        String ics = "BEGIN:VCALENDAR\r\n"
                + "VERSION:2.0\r\n"
                + "PRODID:-//EventSphere//Event Calendar//EN\r\n"
                + "CALSCALE:GREGORIAN\r\n"
                + "BEGIN:VEVENT\r\n"
                + "UID:event-" + event.getId() + "@eventsphere\r\n"
                + "DTSTAMP:" + ICS_FORMAT.format(Instant.now()) + "\r\n"
                + "DTSTART:" + ICS_FORMAT.format(event.getStartAt()) + "\r\n"
                + "DTEND:" + ICS_FORMAT.format(event.getEndAt()) + "\r\n"
                + "SUMMARY:" + escapeIcs(event.getTitle()) + "\r\n"
                + "LOCATION:" + escapeIcs(location) + "\r\n"
                + "DESCRIPTION:" + escapeIcs(event.getDescription()) + "\r\n"
                + "END:VEVENT\r\n"
                + "END:VCALENDAR\r\n";
        return new IcsCalendarResult(event.getSlug(), ics);
    }

    @Transactional
    public EventDetailResponse cloneEvent(UUID organizerId, UUID eventId) {
        Event source = eventService.loadOwnedEvent(organizerId, eventId);
        Instant now = Instant.now();

        Duration duration = Duration.between(source.getStartAt(), source.getEndAt());
        if (duration.isNegative() || duration.isZero()) {
            duration = Duration.ofHours(3);
        }
        Instant newStart = source.getStartAt().isBefore(now.plus(1, ChronoUnit.HOURS))
                ? now.plus(30, ChronoUnit.DAYS)
                : source.getStartAt();
        Instant newEnd = newStart.plus(duration);
        Instant newDeadline = newStart.minus(1, ChronoUnit.HOURS);

        String copyTitle = source.getTitle() + " (Copy)";
        if (copyTitle.length() > 200) {
            copyTitle = copyTitle.substring(0, 200);
        }

        Event clone = new Event();
        clone.setOrganizer(source.getOrganizer());
        clone.setCategory(source.getCategory());
        clone.setVenue(source.getVenue());
        clone.setTitle(copyTitle);
        clone.setSlug(generateCloneSlug(copyTitle));
        clone.setDescription(source.getDescription());
        clone.setCoverImageUrl(source.getCoverImageUrl());
        clone.setStartAt(newStart);
        clone.setEndAt(newEnd);
        clone.setRegistrationDeadline(newDeadline);
        clone.setTimezone(source.getTimezone());
        clone.setStatus(EventStatus.DRAFT);
        clone.setAdminApproved(false);
        clone.setFeatured(false);
        clone.setTotalCapacity(source.getTotalCapacity());
        clone.setCurrency(source.getCurrency());
        Event savedClone = eventRepository.save(clone);

        for (TicketType tier : ticketTypeRepository.findByEventIdOrderByPriceAsc(source.getId())) {
            TicketType tierCopy = new TicketType();
            tierCopy.setEvent(savedClone);
            tierCopy.setCategoryType(tier.getCategoryType());
            tierCopy.setName(tier.getName());
            tierCopy.setDescription(tier.getDescription());
            tierCopy.setPrice(tier.getPrice());
            tierCopy.setCurrency(tier.getCurrency());
            tierCopy.setTotalQuantity(tier.getTotalQuantity());
            tierCopy.setAvailableQuantity(tier.getTotalQuantity());
            tierCopy.setSaleStartAt(now);
            tierCopy.setSaleEndAt(newEnd);
            tierCopy.setMaxPerOrder(tier.getMaxPerOrder());
            tierCopy.setActive(tier.isActive());
            ticketTypeRepository.save(tierCopy);
        }

        Duration shift = Duration.between(source.getStartAt(), newStart);
        for (EventSession session : sessionRepository.findByEventIdOrderByStartAtAsc(source.getId())) {
            EventSession sessionCopy = new EventSession();
            sessionCopy.setEvent(savedClone);
            sessionCopy.setTitle(session.getTitle());
            sessionCopy.setSpeakerName(session.getSpeakerName());
            sessionCopy.setRoomOrStage(session.getRoomOrStage());
            sessionCopy.setDescription(session.getDescription());
            sessionCopy.setStartAt(session.getStartAt().plus(shift));
            sessionCopy.setEndAt(session.getEndAt().plus(shift));
            sessionRepository.save(sessionCopy);
        }

        for (EventFaq faq : faqRepository.findByEventIdOrderBySortOrderAscCreatedAtAsc(source.getId())) {
            EventFaq faqCopy = new EventFaq();
            faqCopy.setEvent(savedClone);
            faqCopy.setQuestion(faq.getQuestion());
            faqCopy.setAnswer(faq.getAnswer());
            faqCopy.setSortOrder(faq.getSortOrder());
            faqRepository.save(faqCopy);
        }

        return eventService.getOrganizerEvent(organizerId, savedClone.getId());
    }

    private String generateCloneSlug(String title) {
        String base = SlugUtils.toSlug(title);
        if (base.isEmpty()) {
            base = "event";
        }
        String suffix = "-" + UUID.randomUUID().toString().substring(0, 8);
        String prefix = base.length() > (220 - suffix.length()) ? base.substring(0, 220 - suffix.length()) : base;
        return prefix + suffix;
    }

    private String escapeIcs(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.replace("\\", "\\\\")
                .replace("\r\n", "\\n")
                .replace("\n", "\\n")
                .replace(",", "\\,")
                .replace(";", "\\;");
    }

    private String trimToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private EventSessionResponse toSessionResponse(EventSession s) {
        return new EventSessionResponse(
                s.getId(), s.getEvent().getId(), s.getTitle(), s.getSpeakerName(),
                s.getRoomOrStage(), s.getDescription(), s.getStartAt(), s.getEndAt()
        );
    }

    private EventFaqResponse toFaqResponse(EventFaq f) {
        return new EventFaqResponse(f.getId(), f.getEvent().getId(), f.getQuestion(), f.getAnswer(), f.getSortOrder());
    }

    private EventAnnouncementResponse toAnnouncementResponse(EventAnnouncement a) {
        return new EventAnnouncementResponse(
                a.getId(), a.getEvent().getId(), a.getAuthor().getFullName(),
                a.getTitle(), a.getMessage(), a.getCreatedAt()
        );
    }

    public record IcsCalendarResult(String slug, String icsContent) {
    }
}
