package com.eventsphere.eventsphere.enterprise.service;

import com.eventsphere.eventsphere.audit.service.AuditLogService;
import com.eventsphere.eventsphere.booking.entity.BookingStatus;
import com.eventsphere.eventsphere.booking.repository.BookingRepository;
import com.eventsphere.eventsphere.common.exception.BadRequestException;
import com.eventsphere.eventsphere.common.exception.ResourceNotFoundException;
import com.eventsphere.eventsphere.enterprise.dto.CreateEventPollRequest;
import com.eventsphere.eventsphere.enterprise.dto.EventEnterpriseDetailResponse;
import com.eventsphere.eventsphere.enterprise.dto.EventEnterpriseMetaSummary;
import com.eventsphere.eventsphere.enterprise.dto.EventNetworkingProfileRequest;
import com.eventsphere.eventsphere.enterprise.dto.EventNetworkingProfileResponse;
import com.eventsphere.eventsphere.enterprise.dto.EventPollOptionResponse;
import com.eventsphere.eventsphere.enterprise.dto.EventPollResponse;
import com.eventsphere.eventsphere.enterprise.dto.EventResourceRequest;
import com.eventsphere.eventsphere.enterprise.dto.EventResourceResponse;
import com.eventsphere.eventsphere.enterprise.dto.EventSponsorRequest;
import com.eventsphere.eventsphere.enterprise.dto.EventSponsorResponse;
import com.eventsphere.eventsphere.enterprise.dto.UpdateEventEnterpriseRequest;
import com.eventsphere.eventsphere.enterprise.entity.EventNetworkingProfile;
import com.eventsphere.eventsphere.enterprise.entity.EventPoll;
import com.eventsphere.eventsphere.enterprise.entity.EventPollOption;
import com.eventsphere.eventsphere.enterprise.entity.EventPollVote;
import com.eventsphere.eventsphere.enterprise.entity.EventResource;
import com.eventsphere.eventsphere.enterprise.entity.EventSponsor;
import com.eventsphere.eventsphere.enterprise.repository.EventNetworkingProfileRepository;
import com.eventsphere.eventsphere.enterprise.repository.EventPollOptionRepository;
import com.eventsphere.eventsphere.enterprise.repository.EventPollRepository;
import com.eventsphere.eventsphere.enterprise.repository.EventPollVoteRepository;
import com.eventsphere.eventsphere.enterprise.repository.EventResourceRepository;
import com.eventsphere.eventsphere.enterprise.repository.EventSponsorRepository;
import com.eventsphere.eventsphere.event.entity.Event;
import com.eventsphere.eventsphere.event.repository.EventRepository;
import com.eventsphere.eventsphere.event.service.EventService;
import com.eventsphere.eventsphere.user.entity.User;
import com.eventsphere.eventsphere.user.entity.UserRole;
import com.eventsphere.eventsphere.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class EventEnterpriseService {

    private static final Set<String> ALLOWED_FORMATS = Set.of("IN_PERSON", "VIRTUAL", "HYBRID");
    private static final Set<String> ALLOWED_AGES = Set.of("ALL_AGES", "18_PLUS", "21_PLUS");
    private static final Set<String> ALLOWED_TIERS = Set.of("PLATINUM", "GOLD", "SILVER", "COMMUNITY", "MEDIA");

    private final EventService eventService;
    private final EventRepository eventRepository;
    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;
    private final EventSponsorRepository sponsorRepository;
    private final EventPollRepository pollRepository;
    private final EventPollOptionRepository pollOptionRepository;
    private final EventPollVoteRepository pollVoteRepository;
    private final EventResourceRepository resourceRepository;
    private final EventNetworkingProfileRepository networkingRepository;
    private final AuditLogService auditLogService;

    public EventEnterpriseService(
            EventService eventService,
            EventRepository eventRepository,
            BookingRepository bookingRepository,
            UserRepository userRepository,
            EventSponsorRepository sponsorRepository,
            EventPollRepository pollRepository,
            EventPollOptionRepository pollOptionRepository,
            EventPollVoteRepository pollVoteRepository,
            EventResourceRepository resourceRepository,
            EventNetworkingProfileRepository networkingRepository,
            AuditLogService auditLogService
    ) {
        this.eventService = eventService;
        this.eventRepository = eventRepository;
        this.bookingRepository = bookingRepository;
        this.userRepository = userRepository;
        this.sponsorRepository = sponsorRepository;
        this.pollRepository = pollRepository;
        this.pollOptionRepository = pollOptionRepository;
        this.pollVoteRepository = pollVoteRepository;
        this.resourceRepository = resourceRepository;
        this.networkingRepository = networkingRepository;
        this.auditLogService = auditLogService;
    }

    @Transactional
    public void recordView(UUID eventId) {
        eventRepository.incrementViewsCount(eventId);
    }

    @Transactional(readOnly = true)
    public Map<UUID, EventEnterpriseMetaSummary> getBatchMeta(List<UUID> eventIds) {
        if (eventIds == null || eventIds.isEmpty()) {
            return Collections.emptyMap();
        }
        Map<UUID, EventEnterpriseMetaSummary> map = new LinkedHashMap<>();
        for (Event e : eventRepository.findAllById(eventIds.stream().distinct().toList())) {
            map.put(e.getId(), new EventEnterpriseMetaSummary(
                    e.getId(),
                    e.getEventFormat(),
                    e.getEventLanguage(),
                    e.getViewsCount()
            ));
        }
        return map;
    }

    @Transactional(readOnly = true)
    public EventEnterpriseDetailResponse getEnterpriseDetails(UUID eventId, UUID optionalUserId, UserRole optionalRole) {
        Event event = eventService.loadEvent(eventId);
        boolean hasAccess = hasPrivilegedOrTicketAccess(event, optionalUserId, optionalRole);

        List<EventSponsorResponse> sponsors = sponsorRepository
                .findByEventIdOrderBySortOrderAscCreatedAtAsc(eventId)
                .stream()
                .map(this::toSponsorResponse)
                .toList();

        List<EventPollResponse> polls = buildPollResponses(eventId, optionalUserId);

        List<EventResourceResponse> resources = resourceRepository
                .findByEventIdOrderByCreatedAtDesc(eventId)
                .stream()
                .map(r -> toResourceResponse(r, hasAccess || !r.isAttendeeOnly()))
                .toList();

        List<EventNetworkingProfileResponse> networking = networkingRepository
                .findByEventIdAndVisibleTrueOrderByCreatedAtDesc(eventId)
                .stream()
                .map(this::toNetworkingResponse)
                .toList();

        return new EventEnterpriseDetailResponse(
                event.getId(),
                event.getEventFormat(),
                event.getStreamPlatform(),
                hasAccess ? event.getStreamUrl() : null,
                hasAccess,
                event.getEventLanguage(),
                event.getAgeRestriction(),
                event.getDressCode(),
                parseTags(event.getTags()),
                event.getRefundPolicy(),
                event.getAccessibilityNotes(),
                event.getViewsCount(),
                sponsors,
                polls,
                resources,
                networking
        );
    }

    @Transactional
    public EventEnterpriseDetailResponse updateMetadata(UUID organizerId, UUID eventId, UpdateEventEnterpriseRequest req) {
        Event event = eventService.loadOwnedEvent(organizerId, eventId);

        if (req.eventFormat() != null && !req.eventFormat().isBlank()) {
            String fmt = req.eventFormat().trim().toUpperCase(Locale.ROOT);
            if (!ALLOWED_FORMATS.contains(fmt)) {
                throw new BadRequestException("Unsupported event format: " + fmt);
            }
            event.setEventFormat(fmt);
        }
        if (req.ageRestriction() != null && !req.ageRestriction().isBlank()) {
            String age = req.ageRestriction().trim().toUpperCase(Locale.ROOT);
            if (!ALLOWED_AGES.contains(age)) {
                throw new BadRequestException("Unsupported age restriction: " + age);
            }
            event.setAgeRestriction(age);
        }
        if (req.eventLanguage() != null && !req.eventLanguage().isBlank()) {
            event.setEventLanguage(req.eventLanguage().trim().toLowerCase(Locale.ROOT));
        }
        event.setStreamUrl(trimToNull(req.streamUrl()));
        event.setStreamPlatform(trimToNull(req.streamPlatform()));
        event.setDressCode(trimToNull(req.dressCode()));
        event.setTags(trimToNull(req.tags()));
        event.setRefundPolicy(trimToNull(req.refundPolicy()));
        event.setAccessibilityNotes(trimToNull(req.accessibilityNotes()));

        eventRepository.saveAndFlush(event);
        auditLogService.record(
                event.getOrganizer(),
                "EVENT_ENTERPRISE_META_UPDATED",
                "EVENT",
                event.getId().toString(),
                "Updated international format/language/accessibility settings for " + event.getTitle(),
                null
        );
        return getEnterpriseDetails(eventId, organizerId, UserRole.ORGANIZER);
    }

    @Transactional
    public EventSponsorResponse addSponsor(UUID organizerId, UUID eventId, EventSponsorRequest req) {
        Event event = eventService.loadOwnedEvent(organizerId, eventId);
        String tier = (req.tier() == null || req.tier().isBlank()) ? "GOLD" : req.tier().trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_TIERS.contains(tier)) {
            tier = "GOLD";
        }
        EventSponsor sponsor = new EventSponsor();
        sponsor.setEvent(event);
        sponsor.setName(req.name().trim());
        sponsor.setTier(tier);
        sponsor.setLogoUrl(trimToNull(req.logoUrl()));
        sponsor.setWebsiteUrl(trimToNull(req.websiteUrl()));
        sponsor.setTagline(trimToNull(req.tagline()));
        sponsor.setSortOrder(req.sortOrder());
        return toSponsorResponse(sponsorRepository.saveAndFlush(sponsor));
    }

    @Transactional
    public void deleteSponsor(UUID organizerId, UUID eventId, UUID sponsorId) {
        eventService.loadOwnedEvent(organizerId, eventId);
        EventSponsor sponsor = sponsorRepository.findByIdAndEventId(sponsorId, eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Sponsor not found"));
        sponsorRepository.delete(sponsor);
    }

    @Transactional
    public EventPollResponse createPoll(UUID organizerId, UUID eventId, CreateEventPollRequest req) {
        Event event = eventService.loadOwnedEvent(organizerId, eventId);
        EventPoll poll = new EventPoll();
        poll.setEvent(event);
        poll.setQuestion(req.question().trim());
        poll.setActive(true);
        EventPoll savedPoll = pollRepository.saveAndFlush(poll);

        int idx = 0;
        for (String label : req.options()) {
            EventPollOption opt = new EventPollOption();
            opt.setPoll(savedPoll);
            opt.setLabel(label.trim());
            opt.setVotesCount(0L);
            opt.setSortOrder(idx++);
            pollOptionRepository.save(opt);
        }
        pollOptionRepository.flush();
        return buildPollResponses(eventId, organizerId).stream()
                .filter(p -> p.id().equals(savedPoll.getId()))
                .findFirst()
                .orElseThrow();
    }

    @Transactional
    public EventPollResponse togglePollActive(UUID organizerId, UUID eventId, UUID pollId) {
        eventService.loadOwnedEvent(organizerId, eventId);
        EventPoll poll = pollRepository.findByIdAndEventId(pollId, eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Poll not found"));
        poll.setActive(!poll.isActive());
        pollRepository.saveAndFlush(poll);
        return buildPollResponses(eventId, organizerId).stream()
                .filter(p -> p.id().equals(pollId))
                .findFirst()
                .orElseThrow();
    }

    @Transactional
    public void deletePoll(UUID organizerId, UUID eventId, UUID pollId) {
        eventService.loadOwnedEvent(organizerId, eventId);
        EventPoll poll = pollRepository.findByIdAndEventId(pollId, eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Poll not found"));
        pollRepository.delete(poll);
    }

    @Transactional
    public EventPollResponse votePoll(UUID userId, UUID eventId, UUID pollId, UUID optionId) {
        eventService.loadEvent(eventId);
        EventPoll poll = pollRepository.findByIdAndEventId(pollId, eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Poll not found"));
        if (!poll.isActive()) {
            throw new BadRequestException("This audience poll is closed");
        }
        EventPollOption chosen = pollOptionRepository.findByIdAndPollId(optionId, pollId)
                .orElseThrow(() -> new ResourceNotFoundException("Poll option not found"));
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        var existingVoteOpt = pollVoteRepository.findByPollIdAndUserId(pollId, userId);
        if (existingVoteOpt.isPresent()) {
            EventPollVote existing = existingVoteOpt.get();
            if (!existing.getOption().getId().equals(chosen.getId())) {
                pollOptionRepository.decrementVote(existing.getOption().getId());
                pollOptionRepository.incrementVote(chosen.getId());
                existing.setOption(chosen);
                pollVoteRepository.saveAndFlush(existing);
            }
        } else {
            EventPollVote vote = new EventPollVote();
            vote.setPoll(poll);
            vote.setOption(chosen);
            vote.setUser(user);
            pollVoteRepository.saveAndFlush(vote);
            pollOptionRepository.incrementVote(chosen.getId());
        }

        return buildPollResponses(eventId, userId).stream()
                .filter(p -> p.id().equals(pollId))
                .findFirst()
                .orElseThrow();
    }

    @Transactional
    public EventResourceResponse addResource(UUID organizerId, UUID eventId, EventResourceRequest req) {
        Event event = eventService.loadOwnedEvent(organizerId, eventId);
        EventResource res = new EventResource();
        res.setEvent(event);
        res.setTitle(req.title().trim());
        res.setDescription(trimToNull(req.description()));
        res.setResourceType((req.resourceType() == null || req.resourceType().isBlank()) ? "SLIDES" : req.resourceType().trim().toUpperCase(Locale.ROOT));
        res.setResourceUrl(req.resourceUrl().trim());
        res.setAttendeeOnly(req.attendeeOnly());
        return toResourceResponse(resourceRepository.saveAndFlush(res), true);
    }

    @Transactional
    public void deleteResource(UUID organizerId, UUID eventId, UUID resourceId) {
        eventService.loadOwnedEvent(organizerId, eventId);
        EventResource res = resourceRepository.findByIdAndEventId(resourceId, eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Resource not found"));
        resourceRepository.delete(res);
    }

    @Transactional(readOnly = true)
    public List<EventNetworkingProfileResponse> listNetworking(UUID eventId) {
        eventService.loadEvent(eventId);
        return networkingRepository.findByEventIdAndVisibleTrueOrderByCreatedAtDesc(eventId)
                .stream()
                .map(this::toNetworkingResponse)
                .toList();
    }

    @Transactional
    public EventNetworkingProfileResponse upsertNetworking(UUID userId, UUID eventId, EventNetworkingProfileRequest req) {
        Event event = eventService.loadEvent(eventId);
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        EventNetworkingProfile profile = networkingRepository.findByEventIdAndUserId(eventId, userId)
                .orElseGet(EventNetworkingProfile::new);
        profile.setEvent(event);
        profile.setUser(user);
        profile.setHeadline(req.headline().trim());
        profile.setCompany(trimToNull(req.company()));
        profile.setLinkedinUrl(trimToNull(req.linkedinUrl()));
        profile.setInterests(trimToNull(req.interests()));
        profile.setLookingFor(trimToNull(req.lookingFor()));
        profile.setVisible(true);
        return toNetworkingResponse(networkingRepository.saveAndFlush(profile));
    }

    @Transactional
    public void removeMyNetworking(UUID userId, UUID eventId) {
        networkingRepository.findByEventIdAndUserId(eventId, userId).ifPresent(networkingRepository::delete);
    }

    private boolean hasPrivilegedOrTicketAccess(Event event, UUID optionalUserId, UserRole optionalRole) {
        if (optionalUserId == null) {
            return false;
        }
        if (optionalRole == UserRole.SUPER_ADMIN || event.getOrganizer().getId().equals(optionalUserId)) {
            return true;
        }
        return bookingRepository.existsByAttendeeIdAndEventIdAndStatus(optionalUserId, event.getId(), BookingStatus.CONFIRMED);
    }

    private List<EventPollResponse> buildPollResponses(UUID eventId, UUID optionalUserId) {
        List<EventPoll> polls = pollRepository.findByEventIdOrderByCreatedAtDesc(eventId);
        if (polls.isEmpty()) {
            return List.of();
        }
        List<UUID> pollIds = polls.stream().map(EventPoll::getId).toList();
        Map<UUID, List<EventPollOption>> optionsByPoll = new HashMap<>();
        for (EventPollOption opt : pollOptionRepository.findByPollIdInOrderBySortOrderAscCreatedAtAsc(pollIds)) {
            optionsByPoll.computeIfAbsent(opt.getPoll().getId(), k -> new java.util.ArrayList<>()).add(opt);
        }

        Map<UUID, UUID> myVotes = new HashMap<>();
        if (optionalUserId != null) {
            for (EventPollVote vote : pollVoteRepository.findByPollIdInAndUserId(pollIds, optionalUserId)) {
                myVotes.put(vote.getPoll().getId(), vote.getOption().getId());
            }
        }

        return polls.stream().map(poll -> {
            List<EventPollOption> opts = optionsByPoll.getOrDefault(poll.getId(), List.of());
            long total = opts.stream().mapToLong(EventPollOption::getVotesCount).sum();
            List<EventPollOptionResponse> optDtos = opts.stream().map(o -> {
                double pct = total > 0 ? Math.round((o.getVotesCount() * 1000.0) / total) / 10.0 : 0.0;
                return new EventPollOptionResponse(o.getId(), o.getLabel(), o.getVotesCount(), pct);
            }).toList();
            return new EventPollResponse(
                    poll.getId(),
                    eventId,
                    poll.getQuestion(),
                    poll.isActive(),
                    total,
                    myVotes.get(poll.getId()),
                    poll.getCreatedAt(),
                    optDtos
            );
        }).toList();
    }

    private List<String> parseTags(String raw) {
        if (raw == null || raw.isBlank()) {
            return List.of();
        }
        return Arrays.stream(raw.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .distinct()
                .toList();
    }

    private String trimToNull(String val) {
        if (val == null) return null;
        String trimmed = val.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private EventSponsorResponse toSponsorResponse(EventSponsor s) {
        return new EventSponsorResponse(
                s.getId(), s.getEvent().getId(), s.getName(), s.getTier(),
                s.getLogoUrl(), s.getWebsiteUrl(), s.getTagline(), s.getSortOrder()
        );
    }

    private EventResourceResponse toResourceResponse(EventResource r, boolean accessible) {
        return new EventResourceResponse(
                r.getId(),
                r.getEvent().getId(),
                r.getTitle(),
                r.getDescription(),
                r.getResourceType(),
                accessible ? r.getResourceUrl() : null,
                r.isAttendeeOnly(),
                accessible,
                r.getCreatedAt()
        );
    }

    private EventNetworkingProfileResponse toNetworkingResponse(EventNetworkingProfile p) {
        return new EventNetworkingProfileResponse(
                p.getId(),
                p.getEvent().getId(),
                p.getUser().getId(),
                p.getUser().getFullName(),
                p.getUser().getRole().name(),
                p.getHeadline(),
                p.getCompany(),
                p.getLinkedinUrl(),
                p.getInterests(),
                p.getLookingFor()
        );
    }
}
