package com.eventsphere.eventsphere.interaction.service;

import com.eventsphere.eventsphere.bookmark.repository.EventBookmarkRepository;
import com.eventsphere.eventsphere.bookmark.service.BookmarkService;
import com.eventsphere.eventsphere.common.dto.PagedResponse;
import com.eventsphere.eventsphere.common.exception.BadRequestException;
import com.eventsphere.eventsphere.common.exception.ForbiddenException;
import com.eventsphere.eventsphere.common.exception.ResourceNotFoundException;
import com.eventsphere.eventsphere.event.entity.Event;
import com.eventsphere.eventsphere.event.entity.EventStatus;
import com.eventsphere.eventsphere.event.service.EventService;
import com.eventsphere.eventsphere.interaction.dto.CreateEventCommentRequest;
import com.eventsphere.eventsphere.interaction.dto.EventCommentResponse;
import com.eventsphere.eventsphere.interaction.dto.EventEngagementSummaryResponse;
import com.eventsphere.eventsphere.interaction.dto.UpdateEventCommentRequest;
import com.eventsphere.eventsphere.interaction.entity.EventComment;
import com.eventsphere.eventsphere.interaction.entity.EventLike;
import com.eventsphere.eventsphere.interaction.entity.EventShare;
import com.eventsphere.eventsphere.interaction.repository.EventCommentRepository;
import com.eventsphere.eventsphere.interaction.repository.EventLikeRepository;
import com.eventsphere.eventsphere.interaction.repository.EventShareRepository;
import com.eventsphere.eventsphere.notification.entity.Notification;
import com.eventsphere.eventsphere.notification.entity.NotificationChannel;
import com.eventsphere.eventsphere.notification.repository.NotificationRepository;
import com.eventsphere.eventsphere.user.entity.User;
import com.eventsphere.eventsphere.user.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
public class EventInteractionService {

    private static final Set<String> ALLOWED_SHARE_CHANNELS = Set.of(
            "COPY_LINK", "WHATSAPP", "TELEGRAM", "X", "LINKEDIN", "FACEBOOK", "EMAIL", "WEB_SHARE"
    );

    private final EventLikeRepository likeRepository;
    private final EventCommentRepository commentRepository;
    private final EventShareRepository shareRepository;
    private final EventBookmarkRepository bookmarkRepository;
    private final BookmarkService bookmarkService;
    private final EventService eventService;
    private final UserRepository userRepository;
    private final NotificationRepository notificationRepository;

    public EventInteractionService(
            EventLikeRepository likeRepository,
            EventCommentRepository commentRepository,
            EventShareRepository shareRepository,
            EventBookmarkRepository bookmarkRepository,
            BookmarkService bookmarkService,
            EventService eventService,
            UserRepository userRepository,
            NotificationRepository notificationRepository
    ) {
        this.likeRepository = likeRepository;
        this.commentRepository = commentRepository;
        this.shareRepository = shareRepository;
        this.bookmarkRepository = bookmarkRepository;
        this.bookmarkService = bookmarkService;
        this.eventService = eventService;
        this.userRepository = userRepository;
        this.notificationRepository = notificationRepository;
    }

    @Transactional(readOnly = true)
    public EventEngagementSummaryResponse getSummary(UUID eventId, UUID optionalUserId) {
        eventService.loadEvent(eventId);
        long likes = likeRepository.countByEventId(eventId);
        long comments = commentRepository.countByEventId(eventId);
        long shares = shareRepository.countByEventId(eventId);
        long saves = bookmarkRepository.countByEventId(eventId);

        boolean liked = optionalUserId != null && likeRepository.existsByUserIdAndEventId(optionalUserId, eventId);
        boolean saved = optionalUserId != null && bookmarkRepository.existsByUserIdAndEventId(optionalUserId, eventId);

        return new EventEngagementSummaryResponse(eventId, likes, liked, comments, shares, saves, saved);
    }

    @Transactional(readOnly = true)
    public Map<UUID, EventEngagementSummaryResponse> getBatchSummaries(List<UUID> rawEventIds, UUID optionalUserId) {
        if (rawEventIds == null || rawEventIds.isEmpty()) {
            return Collections.emptyMap();
        }
        List<UUID> eventIds = rawEventIds.stream().distinct().toList();

        Map<UUID, Long> likesMap = toCountMap(likeRepository.countByEventIds(eventIds));
        Map<UUID, Long> commentsMap = toCountMap(commentRepository.countByEventIds(eventIds));
        Map<UUID, Long> sharesMap = toCountMap(shareRepository.countByEventIds(eventIds));
        Map<UUID, Long> savesMap = toCountMap(bookmarkRepository.countByEventIds(eventIds));

        Set<UUID> likedIds = optionalUserId == null
                ? Collections.emptySet()
                : new HashSet<>(likeRepository.findLikedEventIds(optionalUserId, eventIds));
        Set<UUID> savedIds = optionalUserId == null
                ? Collections.emptySet()
                : new HashSet<>(bookmarkRepository.findBookmarkedEventIds(optionalUserId, eventIds));

        Map<UUID, EventEngagementSummaryResponse> result = new LinkedHashMap<>();
        for (UUID id : eventIds) {
            result.put(id, new EventEngagementSummaryResponse(
                    id,
                    likesMap.getOrDefault(id, 0L),
                    likedIds.contains(id),
                    commentsMap.getOrDefault(id, 0L),
                    sharesMap.getOrDefault(id, 0L),
                    savesMap.getOrDefault(id, 0L),
                    savedIds.contains(id)
            ));
        }
        return result;
    }

    @Transactional
    public EventEngagementSummaryResponse toggleLike(UUID userId, UUID eventId) {
        Event event = loadPostedEvent(eventId);
        var existing = likeRepository.findByUserIdAndEventId(userId, eventId);
        if (existing.isPresent()) {
            likeRepository.delete(existing.get());
            likeRepository.flush();
        } else {
            User user = loadUser(userId);
            EventLike like = new EventLike();
            like.setEvent(event);
            like.setUser(user);
            likeRepository.saveAndFlush(like);
        }
        return getSummary(eventId, userId);
    }

    @Transactional
    public EventEngagementSummaryResponse toggleSave(UUID userId, UUID eventId) {
        loadPostedEvent(eventId);
        if (bookmarkRepository.existsByUserIdAndEventId(userId, eventId)) {
            bookmarkService.unbookmarkEvent(userId, eventId);
        } else {
            bookmarkService.bookmarkEvent(userId, eventId);
        }
        return getSummary(eventId, userId);
    }

    @Transactional
    public EventEngagementSummaryResponse recordShare(UUID optionalUserId, UUID eventId, String rawChannel) {
        Event event = loadPostedEvent(eventId);
        String channel = normalizeChannel(rawChannel);
        EventShare share = new EventShare();
        share.setEvent(event);
        if (optionalUserId != null) {
            userRepository.findById(optionalUserId).ifPresent(share::setUser);
        }
        share.setChannel(channel);
        shareRepository.saveAndFlush(share);
        return getSummary(eventId, optionalUserId);
    }

    @Transactional(readOnly = true)
    public PagedResponse<EventCommentResponse> listComments(UUID eventId, Pageable pageable) {
        Event event = eventService.loadEvent(eventId);
        UUID organizerId = event.getOrganizer().getId();

        Page<EventComment> topLevelPage = commentRepository
                .findByEventIdAndParentCommentIsNullOrderByCreatedAtDesc(eventId, pageable);

        List<UUID> parentIds = topLevelPage.getContent().stream().map(EventComment::getId).toList();
        Map<UUID, List<EventCommentResponse>> repliesByParent = new HashMap<>();
        if (!parentIds.isEmpty()) {
            for (EventComment reply : commentRepository.findByParentCommentIdInOrderByCreatedAtAsc(parentIds)) {
                UUID pId = reply.getParentComment().getId();
                repliesByParent
                        .computeIfAbsent(pId, k -> new java.util.ArrayList<>())
                        .add(toResponse(reply, organizerId, List.of()));
            }
        }

        return PagedResponse.from(topLevelPage.map(c ->
                toResponse(c, organizerId, repliesByParent.getOrDefault(c.getId(), List.of()))
        ));
    }

    @Transactional
    public EventCommentResponse addComment(UUID userId, UUID eventId, CreateEventCommentRequest request) {
        Event event = loadPostedEvent(eventId);
        User author = loadUser(userId);

        EventComment parent = null;
        if (request.parentCommentId() != null) {
            EventComment target = commentRepository.findByIdAndEventId(request.parentCommentId(), eventId)
                    .orElseThrow(() -> new ResourceNotFoundException("Parent comment not found for this event"));
            parent = target.getParentComment() != null ? target.getParentComment() : target;
        }

        EventComment comment = new EventComment();
        comment.setEvent(event);
        comment.setUser(author);
        comment.setParentComment(parent);
        comment.setContent(request.content().trim());
        comment.setEdited(false);

        EventComment saved = commentRepository.saveAndFlush(comment);

        if (parent != null && !parent.getUser().getId().equals(userId)) {
            createInAppNotification(
                    parent.getUser(),
                    "EVENT_COMMENT_REPLY",
                    "New reply on " + event.getTitle(),
                    author.getFullName() + " replied to your comment on \"" + event.getTitle() + "\".",
                    "EVENT",
                    event.getId()
            );
        } else if (!event.getOrganizer().getId().equals(userId)) {
            createInAppNotification(
                    event.getOrganizer(),
                    "EVENT_COMMENT",
                    "New comment on " + event.getTitle(),
                    author.getFullName() + " commented on \"" + event.getTitle() + "\".",
                    "EVENT",
                    event.getId()
            );
        }

        return toResponse(saved, event.getOrganizer().getId(), List.of());
    }

    @Transactional
    public EventCommentResponse editComment(UUID userId, UUID eventId, UUID commentId, UpdateEventCommentRequest request) {
        Event event = eventService.loadEvent(eventId);
        EventComment comment = commentRepository.findByIdAndEventId(commentId, eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Comment not found"));
        if (!comment.getUser().getId().equals(userId)) {
            throw new ForbiddenException("You can only edit your own comments");
        }
        comment.setContent(request.content().trim());
        comment.setEdited(true);
        EventComment saved = commentRepository.saveAndFlush(comment);

        List<EventCommentResponse> replies = comment.getParentComment() == null
                ? commentRepository.findByParentCommentIdInOrderByCreatedAtAsc(List.of(saved.getId())).stream()
                        .map(r -> toResponse(r, event.getOrganizer().getId(), List.of()))
                        .toList()
                : List.of();
        return toResponse(saved, event.getOrganizer().getId(), replies);
    }

    @Transactional
    public void deleteComment(UUID userId, boolean isAdmin, UUID eventId, UUID commentId) {
        Event event = eventService.loadEvent(eventId);
        EventComment comment = commentRepository.findByIdAndEventId(commentId, eventId)
                .orElseThrow(() -> new ResourceNotFoundException("Comment not found"));
        boolean isAuthor = comment.getUser().getId().equals(userId);
        boolean isEventOrganizer = event.getOrganizer().getId().equals(userId);
        if (!isAuthor && !isEventOrganizer && !isAdmin) {
            throw new ForbiddenException("You do not have permission to delete this comment");
        }
        commentRepository.delete(comment);
    }

    private Event loadPostedEvent(UUID eventId) {
        Event event = eventService.loadEvent(eventId);
        if (event.getStatus() != EventStatus.PUBLISHED && event.getStatus() != EventStatus.COMPLETED) {
            throw new BadRequestException("Interactions are only available on posted events");
        }
        return event;
    }

    private User loadUser(UUID userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private String normalizeChannel(String rawChannel) {
        if (rawChannel == null || rawChannel.isBlank()) {
            return "COPY_LINK";
        }
        String normalized = rawChannel.trim().toUpperCase();
        return ALLOWED_SHARE_CHANNELS.contains(normalized) ? normalized : "COPY_LINK";
    }

    private Map<UUID, Long> toCountMap(List<Object[]> rows) {
        Map<UUID, Long> map = new HashMap<>();
        for (Object[] row : rows) {
            map.put((UUID) row[0], ((Number) row[1]).longValue());
        }
        return map;
    }

    private void createInAppNotification(
            User recipient,
            String type,
            String title,
            String message,
            String refType,
            UUID refId
    ) {
        Notification notification = new Notification();
        notification.setUser(recipient);
        notification.setNotificationType(type);
        notification.setChannel(NotificationChannel.IN_APP);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setReferenceType(refType);
        notification.setReferenceId(refId);
        notification.setRead(false);
        notificationRepository.save(notification);
    }

    private EventCommentResponse toResponse(EventComment c, UUID organizerId, List<EventCommentResponse> replies) {
        User author = c.getUser();
        return new EventCommentResponse(
                c.getId(),
                c.getEvent().getId(),
                c.getParentComment() != null ? c.getParentComment().getId() : null,
                author.getId(),
                author.getFullName(),
                author.getRole().name(),
                author.getId().equals(organizerId),
                c.getContent(),
                c.isEdited(),
                c.getCreatedAt(),
                c.getUpdatedAt(),
                replies
        );
    }
}
