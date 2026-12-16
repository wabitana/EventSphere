package com.eventsphere.eventsphere.follow.service;

import com.eventsphere.eventsphere.common.exception.BadRequestException;
import com.eventsphere.eventsphere.common.exception.ResourceNotFoundException;
import com.eventsphere.eventsphere.event.dto.EventSummaryResponse;
import com.eventsphere.eventsphere.event.entity.Event;
import com.eventsphere.eventsphere.event.entity.EventStatus;
import com.eventsphere.eventsphere.event.event.EventPublishedEvent;
import com.eventsphere.eventsphere.event.repository.EventRepository;
import com.eventsphere.eventsphere.event.service.EventService;
import com.eventsphere.eventsphere.follow.dto.OrganizerFollowStatsResponse;
import com.eventsphere.eventsphere.follow.dto.PublicOrganizerProfileResponse;
import com.eventsphere.eventsphere.follow.entity.OrganizerFollow;
import com.eventsphere.eventsphere.follow.repository.OrganizerFollowRepository;
import com.eventsphere.eventsphere.notification.service.NotificationService;
import com.eventsphere.eventsphere.review.repository.ReviewRepository;
import com.eventsphere.eventsphere.user.entity.OrganizerApprovalStatus;
import com.eventsphere.eventsphere.user.entity.OrganizerProfile;
import com.eventsphere.eventsphere.user.entity.User;
import com.eventsphere.eventsphere.user.entity.UserRole;
import com.eventsphere.eventsphere.user.repository.OrganizerProfileRepository;
import com.eventsphere.eventsphere.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;
import java.util.UUID;

@Service
public class FollowService {

    private final OrganizerFollowRepository followRepository;
    private final UserRepository userRepository;
    private final OrganizerProfileRepository organizerProfileRepository;
    private final EventRepository eventRepository;
    private final ReviewRepository reviewRepository;
    private final EventService eventService;
    private final NotificationService notificationService;

    public FollowService(
            OrganizerFollowRepository followRepository,
            UserRepository userRepository,
            OrganizerProfileRepository organizerProfileRepository,
            EventRepository eventRepository,
            ReviewRepository reviewRepository,
            EventService eventService,
            NotificationService notificationService
    ) {
        this.followRepository = followRepository;
        this.userRepository = userRepository;
        this.organizerProfileRepository = organizerProfileRepository;
        this.eventRepository = eventRepository;
        this.reviewRepository = reviewRepository;
        this.eventService = eventService;
        this.notificationService = notificationService;
    }

    @Transactional
    public OrganizerFollowStatsResponse follow(UUID followerId, UUID organizerId) {
        if (followerId.equals(organizerId)) {
            throw new BadRequestException("You cannot follow yourself");
        }
        User organizer = userRepository.findById(organizerId)
                .orElseThrow(() -> new ResourceNotFoundException("Organizer not found"));
        if (organizer.getRole() != UserRole.ORGANIZER) {
            throw new BadRequestException("Target account is not an event organizer");
        }
        if (!followRepository.existsByFollowerIdAndOrganizerId(followerId, organizerId)) {
            User follower = userRepository.findById(followerId)
                    .orElseThrow(() -> new ResourceNotFoundException("User not found"));
            OrganizerFollow follow = new OrganizerFollow();
            follow.setFollower(follower);
            follow.setOrganizer(organizer);
            followRepository.save(follow);
        }
        return buildStats(organizer, true);
    }

    @Transactional
    public OrganizerFollowStatsResponse unfollow(UUID followerId, UUID organizerId) {
        User organizer = userRepository.findById(organizerId)
                .orElseThrow(() -> new ResourceNotFoundException("Organizer not found"));
        followRepository.findByFollowerIdAndOrganizerId(followerId, organizerId)
                .ifPresent(followRepository::delete);
        return buildStats(organizer, false);
    }

    @Transactional(readOnly = true)
    public OrganizerFollowStatsResponse getStats(UUID viewerId, UUID organizerId) {
        User organizer = userRepository.findById(organizerId)
                .orElseThrow(() -> new ResourceNotFoundException("Organizer not found"));
        boolean following = viewerId != null && followRepository.existsByFollowerIdAndOrganizerId(viewerId, organizerId);
        return buildStats(organizer, following);
    }

    @Transactional(readOnly = true)
    public List<OrganizerFollowStatsResponse> listMyFollowing(UUID followerId) {
        return followRepository.findByFollowerIdOrderByCreatedAtDesc(followerId).stream()
                .map(f -> buildStats(f.getOrganizer(), true))
                .toList();
    }

    @Transactional(readOnly = true)
    public PublicOrganizerProfileResponse getPublicProfile(UUID viewerId, UUID organizerId) {
        User organizer = userRepository.findById(organizerId)
                .orElseThrow(() -> new ResourceNotFoundException("Organizer not found"));
        OrganizerProfile profile = organizerProfileRepository.findByUserId(organizerId).orElse(null);

        List<Event> published = eventRepository.findByOrganizerId(organizerId).stream()
                .filter(e -> e.getStatus() == EventStatus.PUBLISHED)
                .toList();
        List<EventSummaryResponse> eventSummaries = eventService.toSummaries(published);

        double ratingSum = 0.0;
        int ratedEvents = 0;
        for (Event ev : published) {
            Double avg = reviewRepository.findAverageRatingByEventId(ev.getId());
            if (avg != null && avg > 0) {
                ratingSum += avg;
                ratedEvents++;
            }
        }
        double avgRating = ratedEvents == 0 ? 0.0 : Math.round((ratingSum / ratedEvents) * 100.0) / 100.0;

        boolean following = viewerId != null && followRepository.existsByFollowerIdAndOrganizerId(viewerId, organizerId);
        long followersCount = followRepository.countByOrganizerId(organizerId);

        return new PublicOrganizerProfileResponse(
                organizer.getId(),
                profile != null ? profile.getOrganizationName() : organizer.getFullName(),
                profile != null ? profile.getBio() : null,
                profile != null ? profile.getWebsiteUrl() : null,
                profile != null ? profile.getContactEmail() : null,
                profile != null && profile.getApprovalStatus() == OrganizerApprovalStatus.APPROVED,
                followersCount,
                following,
                avgRating,
                eventSummaries
        );
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onEventPublished(EventPublishedEvent event) {
        List<OrganizerFollow> followers = followRepository.findByOrganizerId(event.organizerId());
        for (OrganizerFollow follow : followers) {
            notificationService.notifyUser(
                    follow.getFollower(),
                    "FOLLOWED_ORGANIZER_NEW_EVENT",
                    "New Event Drop: " + event.eventTitle(),
                    "An organizer you follow just published '" + event.eventTitle() + "'.",
                    "EVENT",
                    event.eventId()
            );
        }
    }

    private OrganizerFollowStatsResponse buildStats(User organizer, boolean following) {
        String displayName = organizerProfileRepository.findByUserId(organizer.getId())
                .map(OrganizerProfile::getOrganizationName)
                .orElse(organizer.getFullName());
        long count = followRepository.countByOrganizerId(organizer.getId());
        return new OrganizerFollowStatsResponse(organizer.getId(), displayName, count, following);
    }
}
