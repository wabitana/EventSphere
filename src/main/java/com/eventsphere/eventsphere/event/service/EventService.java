package com.eventsphere.eventsphere.event.service;

import com.eventsphere.eventsphere.category.entity.Category;
import com.eventsphere.eventsphere.category.service.CategoryService;
import com.eventsphere.eventsphere.common.dto.PagedResponse;
import com.eventsphere.eventsphere.common.exception.BadRequestException;
import com.eventsphere.eventsphere.common.exception.ConflictException;
import com.eventsphere.eventsphere.common.exception.ForbiddenException;
import com.eventsphere.eventsphere.common.exception.ResourceNotFoundException;
import com.eventsphere.eventsphere.common.util.SlugUtils;
import com.eventsphere.eventsphere.event.dto.CreateEventRequest;
import com.eventsphere.eventsphere.event.dto.EventDetailResponse;
import com.eventsphere.eventsphere.event.dto.EventFilterRequest;
import com.eventsphere.eventsphere.event.dto.EventSummaryResponse;
import com.eventsphere.eventsphere.event.dto.UpdateEventRequest;
import com.eventsphere.eventsphere.event.entity.Event;
import com.eventsphere.eventsphere.event.entity.EventStatus;
import com.eventsphere.eventsphere.event.event.EventPublishedEvent;
import com.eventsphere.eventsphere.event.mapper.EventMapper;
import com.eventsphere.eventsphere.event.repository.EventRepository;
import com.eventsphere.eventsphere.event.specification.EventSpecifications;
import com.eventsphere.eventsphere.ticket.repository.TicketTypeRepository;
import com.eventsphere.eventsphere.user.entity.OrganizerApprovalStatus;
import com.eventsphere.eventsphere.user.entity.OrganizerProfile;
import com.eventsphere.eventsphere.user.entity.User;
import com.eventsphere.eventsphere.user.repository.OrganizerProfileRepository;
import com.eventsphere.eventsphere.user.repository.UserRepository;
import com.eventsphere.eventsphere.venue.entity.Venue;
import com.eventsphere.eventsphere.venue.service.VenueService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Event discovery, organizer lifecycle management, ownership enforcement, and Super Admin moderation.
 */
@Service
public class EventService {

    private final EventRepository eventRepository;
    private final CategoryService categoryService;
    private final VenueService venueService;
    private final UserRepository userRepository;
    private final OrganizerProfileRepository organizerProfileRepository;
    private final TicketTypeRepository ticketTypeRepository;
    private final EventMapper eventMapper;
    private final ApplicationEventPublisher eventPublisher;

    public EventService(
            EventRepository eventRepository,
            CategoryService categoryService,
            VenueService venueService,
            UserRepository userRepository,
            OrganizerProfileRepository organizerProfileRepository,
            TicketTypeRepository ticketTypeRepository,
            EventMapper eventMapper
    ) {
        this(eventRepository, categoryService, venueService, userRepository, organizerProfileRepository,
                ticketTypeRepository, eventMapper, null);
    }

    @Autowired
    public EventService(
            EventRepository eventRepository,
            CategoryService categoryService,
            VenueService venueService,
            UserRepository userRepository,
            OrganizerProfileRepository organizerProfileRepository,
            TicketTypeRepository ticketTypeRepository,
            EventMapper eventMapper,
            ApplicationEventPublisher eventPublisher
    ) {
        this.eventRepository = eventRepository;
        this.categoryService = categoryService;
        this.venueService = venueService;
        this.userRepository = userRepository;
        this.organizerProfileRepository = organizerProfileRepository;
        this.ticketTypeRepository = ticketTypeRepository;
        this.eventMapper = eventMapper;
        this.eventPublisher = eventPublisher;
    }

    @Transactional(readOnly = true)
    public PagedResponse<EventSummaryResponse> listPublicEvents(EventFilterRequest filter, Pageable pageable) {
        Page<Event> page = eventRepository.findAll(EventSpecifications.publishedWithFilters(filter), pageable);
        return toPagedSummary(page);
    }

    @Transactional(readOnly = true)
    public PagedResponse<EventSummaryResponse> listFeaturedEvents(Pageable pageable) {
        Page<Event> page = eventRepository.findByStatusAndFeaturedTrue(EventStatus.PUBLISHED, pageable);
        return toPagedSummary(page);
    }

    @Transactional(readOnly = true)
    public EventDetailResponse getPublicEventById(UUID eventId) {
        Event event = loadEvent(eventId);
        if (event.getStatus() != EventStatus.PUBLISHED) {
            throw new ResourceNotFoundException("Event not found");
        }
        return toDetailResponse(event);
    }

    @Transactional(readOnly = true)
    public EventDetailResponse getPublicEventBySlug(String slug) {
        Event event = eventRepository.findBySlug(slug)
                .filter(e -> e.getStatus() == EventStatus.PUBLISHED)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found"));
        return toDetailResponse(event);
    }

    @Transactional(readOnly = true)
    public PagedResponse<EventSummaryResponse> listOrganizerEvents(
            UUID organizerId,
            EventStatus statusFilter,
            Pageable pageable
    ) {
        Page<Event> page = statusFilter == null
                ? eventRepository.findByOrganizerId(organizerId, pageable)
                : eventRepository.findAll((root, query, cb) -> cb.and(
                        cb.equal(root.get("organizer").get("id"), organizerId),
                        cb.equal(root.get("status"), statusFilter)
                ), pageable);
        return toPagedSummary(page);
    }

    @Transactional(readOnly = true)
    public EventDetailResponse getOrganizerEvent(UUID organizerId, UUID eventId) {
        Event event = loadOwnedEvent(organizerId, eventId);
        return toDetailResponse(event);
    }

    @Transactional
    public EventDetailResponse createEvent(UUID organizerId, CreateEventRequest request) {
        User organizer = loadUser(organizerId);
        verifyOrganizerApproved(organizerId);

        Category category = categoryService.findCategory(request.categoryId());
        if (!category.isActive()) {
            throw new BadRequestException("Selected category is inactive");
        }
        Venue venue = venueService.findVenue(request.venueId());

        validateScheduleAndCapacity(
                request.startAt(),
                request.endAt(),
                request.registrationDeadline(),
                request.totalCapacity(),
                venue
        );

        Event event = new Event();
        event.setOrganizer(organizer);
        event.setCategory(category);
        event.setVenue(venue);
        event.setTitle(request.title().trim());
        event.setSlug(generateUniqueSlug(request.title()));
        event.setDescription(request.description().trim());
        event.setCoverImageUrl(trimToNull(request.coverImageUrl()));
        event.setStartAt(request.startAt());
        event.setEndAt(request.endAt());
        event.setRegistrationDeadline(request.registrationDeadline());
        event.setTimezone(resolveTimezone(request.timezone(), venue));
        event.setTotalCapacity(request.totalCapacity());
        event.setCurrency(resolveCurrency(request.currency()));
        event.setStatus(EventStatus.DRAFT);
        event.setAdminApproved(false);

        return toDetailResponse(eventRepository.save(event));
    }

    @Transactional
    public EventDetailResponse updateEvent(UUID organizerId, UUID eventId, UpdateEventRequest request) {
        Event event = loadOwnedEvent(organizerId, eventId);
        if (event.getStatus() == EventStatus.CANCELLED || event.getStatus() == EventStatus.COMPLETED) {
            throw new ConflictException("Cancelled or completed events cannot be modified");
        }

        Category category = categoryService.findCategory(request.categoryId());
        if (!category.isActive()) {
            throw new BadRequestException("Selected category is inactive");
        }
        Venue venue = venueService.findVenue(request.venueId());

        validateScheduleAndCapacity(
                request.startAt(),
                request.endAt(),
                request.registrationDeadline(),
                request.totalCapacity(),
                venue
        );

        event.setCategory(category);
        event.setVenue(venue);
        event.setTitle(request.title().trim());
        event.setDescription(request.description().trim());
        event.setCoverImageUrl(trimToNull(request.coverImageUrl()));
        event.setStartAt(request.startAt());
        event.setEndAt(request.endAt());
        event.setRegistrationDeadline(request.registrationDeadline());
        event.setTimezone(resolveTimezone(request.timezone(), venue));
        event.setTotalCapacity(request.totalCapacity());
        event.setCurrency(resolveCurrency(request.currency()));

        if (event.getStatus() == EventStatus.REJECTED) {
            event.setStatus(EventStatus.DRAFT);
            event.setRejectionReason(null);
            event.setAdminApproved(false);
        }

        return toDetailResponse(eventRepository.save(event));
    }

    @Transactional
    public void deleteDraftEvent(UUID organizerId, UUID eventId) {
        Event event = loadOwnedEvent(organizerId, eventId);
        if (event.getStatus() != EventStatus.DRAFT) {
            throw new ConflictException("Only DRAFT events can be deleted");
        }
        eventRepository.delete(event);
    }

    @Transactional
    public EventDetailResponse submitForApproval(UUID organizerId, UUID eventId) {
        verifyOrganizerApproved(organizerId);
        Event event = loadOwnedEvent(organizerId, eventId);
        if (event.getStatus() != EventStatus.DRAFT && event.getStatus() != EventStatus.REJECTED) {
            throw new ConflictException("Only DRAFT or REJECTED events can be submitted for approval");
        }
        event.setStatus(EventStatus.PENDING_APPROVAL);
        event.setAdminApproved(false);
        event.setRejectionReason(null);
        return toDetailResponse(eventRepository.save(event));
    }

    @Transactional
    public EventDetailResponse publishApprovedEvent(UUID organizerId, UUID eventId) {
        verifyOrganizerApproved(organizerId);
        Event event = loadOwnedEvent(organizerId, eventId);
        if (!event.isAdminApproved()) {
            throw new ForbiddenException("Event must be approved by an administrator before publishing");
        }
        if (event.getStatus() == EventStatus.CANCELLED || event.getStatus() == EventStatus.COMPLETED) {
            throw new ConflictException("Cancelled or completed events cannot be published");
        }
        boolean newlyPublished = event.getStatus() != EventStatus.PUBLISHED;
        if (newlyPublished) {
            event.setStatus(EventStatus.PUBLISHED);
            event.setPublishedAt(Instant.now());
        }
        Event saved = eventRepository.save(event);
        if (newlyPublished && eventPublisher != null) {
            eventPublisher.publishEvent(new EventPublishedEvent(saved.getId(), saved.getOrganizer().getId(), saved.getTitle()));
        }
        return toDetailResponse(saved);
    }

    @Transactional
    public EventDetailResponse cancelEvent(UUID organizerId, UUID eventId) {
        Event event = loadOwnedEvent(organizerId, eventId);
        if (event.getStatus() == EventStatus.COMPLETED || event.getStatus() == EventStatus.CANCELLED) {
            throw new ConflictException("Event is already cancelled or completed");
        }
        event.setStatus(EventStatus.CANCELLED);
        return toDetailResponse(eventRepository.save(event));
    }

    @Transactional(readOnly = true)
    public PagedResponse<EventSummaryResponse> listEventsForAdmin(EventStatus statusFilter, Pageable pageable) {
        Page<Event> page = statusFilter == null
                ? eventRepository.findAll(pageable)
                : eventRepository.findByStatus(statusFilter, pageable);
        return toPagedSummary(page);
    }

    @Transactional
    public EventDetailResponse approveEvent(UUID adminId, UUID eventId, boolean publishImmediately) {
        Event event = loadEvent(eventId);
        if (event.getStatus() != EventStatus.PENDING_APPROVAL) {
            throw new ConflictException("Only PENDING_APPROVAL events can be approved");
        }
        User admin = loadUser(adminId);
        Instant now = Instant.now();

        event.setAdminApproved(true);
        event.setModeratedBy(admin);
        event.setModeratedAt(now);
        event.setRejectionReason(null);
        if (publishImmediately) {
            event.setStatus(EventStatus.PUBLISHED);
            event.setPublishedAt(now);
        }

        Event saved = eventRepository.save(event);
        if (publishImmediately && eventPublisher != null) {
            eventPublisher.publishEvent(new EventPublishedEvent(saved.getId(), saved.getOrganizer().getId(), saved.getTitle()));
        }
        return toDetailResponse(saved);
    }

    @Transactional
    public EventDetailResponse rejectEvent(UUID adminId, UUID eventId, String reason) {
        Event event = loadEvent(eventId);
        if (event.getStatus() != EventStatus.PENDING_APPROVAL) {
            throw new ConflictException("Only PENDING_APPROVAL events can be rejected");
        }
        User admin = loadUser(adminId);

        event.setAdminApproved(false);
        event.setStatus(EventStatus.REJECTED);
        event.setRejectionReason(reason.trim());
        event.setModeratedBy(admin);
        event.setModeratedAt(Instant.now());

        return toDetailResponse(eventRepository.save(event));
    }

    @Transactional
    public EventDetailResponse setFeatured(UUID eventId, boolean featured) {
        Event event = loadEvent(eventId);
        if (featured && event.getStatus() != EventStatus.PUBLISHED) {
            throw new ConflictException("Only PUBLISHED events can be featured");
        }
        event.setFeatured(featured);
        return toDetailResponse(eventRepository.save(event));
    }

    @Transactional
    public EventDetailResponse cancelEventAsAdmin(UUID eventId) {
        Event event = loadEvent(eventId);
        if (event.getStatus() == EventStatus.COMPLETED || event.getStatus() == EventStatus.CANCELLED) {
            throw new ConflictException("Event is already cancelled or completed");
        }
        event.setStatus(EventStatus.CANCELLED);
        event.setFeatured(false);
        return toDetailResponse(eventRepository.save(event));
    }

    @Transactional
    public void deleteEventAsAdmin(UUID eventId) {
        Event event = loadEvent(eventId);
        if (event.getStatus() == EventStatus.PUBLISHED) {
            throw new ConflictException("Cancel a published event before deleting it");
        }
        try {
            eventRepository.delete(event);
            eventRepository.flush();
        } catch (org.springframework.dao.DataIntegrityViolationException ex) {
            throw new ConflictException("Cannot delete event with existing bookings or tickets; cancel it instead.");
        }
    }

    @Transactional(readOnly = true)
    public String exportEventsCsv() {
        StringBuilder csv = new StringBuilder("ID,Title,Status,Category,City,Organizer,Capacity,Start At,Currency\n");
        for (Event e : eventRepository.findAll()) {
            csv.append(e.getId()).append(',')
                    .append(csvEscape(e.getTitle())).append(',')
                    .append(e.getStatus().name()).append(',')
                    .append(csvEscape(e.getCategory().getName())).append(',')
                    .append(csvEscape(e.getVenue().getCity())).append(',')
                    .append(csvEscape(e.getOrganizer().getFullName())).append(',')
                    .append(e.getTotalCapacity()).append(',')
                    .append(e.getStartAt() != null ? e.getStartAt().toString() : "").append(',')
                    .append(e.getCurrency())
                    .append('\n');
        }
        return csv.toString();
    }

    private String csvEscape(String v) {
        if (v == null) return "\"\"";
        return "\"" + v.replace("\"", "\"\"") + "\"";
    }

    public Event loadOwnedEvent(UUID organizerId, UUID eventId) {
        Event event = loadEvent(eventId);
        if (!event.getOrganizer().getId().equals(organizerId)) {
            throw new ForbiddenException("You do not own this event");
        }
        return event;
    }

    public Event loadEvent(UUID eventId) {
        return eventRepository.findById(eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Event not found"));
    }

    private void verifyOrganizerApproved(UUID organizerId) {
        OrganizerProfile profile = organizerProfileRepository.findByUserId(organizerId)
                .orElseThrow(() -> new ForbiddenException("Organizer profile is required"));
        if (profile.getApprovalStatus() != OrganizerApprovalStatus.APPROVED) {
            throw new ForbiddenException("Organizer account is pending administrative approval");
        }
    }

    private void validateScheduleAndCapacity(
            Instant startAt,
            Instant endAt,
            Instant registrationDeadline,
            int totalCapacity,
            Venue venue
    ) {
        if (!endAt.isAfter(startAt)) {
            throw new BadRequestException("Event end time must be after start time");
        }
        if (registrationDeadline.isAfter(endAt)) {
            throw new BadRequestException("Registration deadline cannot be after event end time");
        }
        if (totalCapacity > venue.getCapacity()) {
            throw new BadRequestException("Event total capacity cannot exceed venue capacity (" + venue.getCapacity() + ")");
        }
    }

    private String resolveTimezone(String requestedTimezone, Venue venue) {
        String candidate = (requestedTimezone == null || requestedTimezone.isBlank())
                ? venue.getTimezone()
                : requestedTimezone.trim();
        try {
            return ZoneId.of(candidate).getId();
        } catch (DateTimeException ex) {
            throw new BadRequestException("Invalid IANA timezone: " + candidate);
        }
    }

    private String resolveCurrency(String currency) {
        return (currency == null || currency.isBlank()) ? "ETB" : currency.trim();
    }

    private String generateUniqueSlug(String title) {
        String base = SlugUtils.toSlug(title);
        if (base.isEmpty()) {
            base = "event";
        }
        String candidate = base.length() > 200 ? base.substring(0, 200) : base;
        if (!eventRepository.existsBySlug(candidate)) {
            return candidate;
        }
        String suffix = "-" + UUID.randomUUID().toString().substring(0, 8);
        String prefix = candidate.length() > (220 - suffix.length())
                ? candidate.substring(0, 220 - suffix.length())
                : candidate;
        return prefix + suffix;
    }

    public List<EventSummaryResponse> toSummaries(List<Event> events) {
        if (events == null || events.isEmpty()) {
            return List.of();
        }
        List<UUID> eventIds = events.stream().map(Event::getId).toList();
        Set<UUID> organizerIds = events.stream().map(e -> e.getOrganizer().getId()).collect(Collectors.toSet());
        Map<UUID, BigDecimal[]> priceBounds = loadPriceBounds(eventIds);
        Map<UUID, String> organizerNames = loadOrganizerDisplayNames(organizerIds);

        return events.stream().map(event -> {
            BigDecimal[] bounds = priceBounds.get(event.getId());
            BigDecimal minPrice = bounds != null ? bounds[0] : null;
            BigDecimal maxPrice = bounds != null ? bounds[1] : null;
            String orgName = organizerNames.getOrDefault(event.getOrganizer().getId(), event.getOrganizer().getFullName());
            return eventMapper.toSummary(event, orgName, minPrice, maxPrice);
        }).toList();
    }

    private PagedResponse<EventSummaryResponse> toPagedSummary(Page<Event> page) {
        List<Event> events = page.getContent();
        if (events.isEmpty()) {
            return PagedResponse.from(page.map(e -> eventMapper.toSummary(e, e.getOrganizer().getFullName(), null, null)));
        }

        List<UUID> eventIds = events.stream().map(Event::getId).toList();
        Set<UUID> organizerIds = events.stream().map(e -> e.getOrganizer().getId()).collect(Collectors.toSet());

        Map<UUID, BigDecimal[]> priceBounds = loadPriceBounds(eventIds);
        Map<UUID, String> organizerNames = loadOrganizerDisplayNames(organizerIds);

        Page<EventSummaryResponse> mapped = page.map(event -> {
            BigDecimal[] bounds = priceBounds.get(event.getId());
            BigDecimal minPrice = bounds != null ? bounds[0] : null;
            BigDecimal maxPrice = bounds != null ? bounds[1] : null;
            String orgName = organizerNames.getOrDefault(event.getOrganizer().getId(), event.getOrganizer().getFullName());
            return eventMapper.toSummary(event, orgName, minPrice, maxPrice);
        });
        return PagedResponse.from(mapped);
    }

    private EventDetailResponse toDetailResponse(Event event) {
        Map<UUID, BigDecimal[]> boundsMap = loadPriceBounds(List.of(event.getId()));
        BigDecimal[] bounds = boundsMap.get(event.getId());
        String orgName = organizerProfileRepository.findByUserId(event.getOrganizer().getId())
                .map(OrganizerProfile::getOrganizationName)
                .orElse(event.getOrganizer().getFullName());

        return eventMapper.toDetail(
                event,
                orgName,
                bounds != null ? bounds[0] : null,
                bounds != null ? bounds[1] : null
        );
    }

    private Map<UUID, BigDecimal[]> loadPriceBounds(List<UUID> eventIds) {
        Map<UUID, BigDecimal[]> result = new HashMap<>();
        for (Object[] row : ticketTypeRepository.findActivePriceBoundsByEventIds(eventIds)) {
            UUID eventId = (UUID) row[0];
            BigDecimal min = (BigDecimal) row[1];
            BigDecimal max = (BigDecimal) row[2];
            result.put(eventId, new BigDecimal[]{min, max});
        }
        return result;
    }

    private Map<UUID, String> loadOrganizerDisplayNames(Set<UUID> organizerIds) {
        return organizerProfileRepository.findByUserIdIn(organizerIds).stream()
                .collect(Collectors.toMap(
                        p -> p.getUser().getId(),
                        OrganizerProfile::getOrganizationName,
                        (a, b) -> a
                ));
    }

    private User loadUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
