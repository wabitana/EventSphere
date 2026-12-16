package com.eventsphere.eventsphere.interaction;

import com.eventsphere.eventsphere.bookmark.dto.BookmarkStatusResponse;
import com.eventsphere.eventsphere.bookmark.repository.EventBookmarkRepository;
import com.eventsphere.eventsphere.bookmark.service.BookmarkService;
import com.eventsphere.eventsphere.common.exception.BadRequestException;
import com.eventsphere.eventsphere.common.exception.ForbiddenException;
import com.eventsphere.eventsphere.event.entity.Event;
import com.eventsphere.eventsphere.event.entity.EventStatus;
import com.eventsphere.eventsphere.event.service.EventService;
import com.eventsphere.eventsphere.interaction.dto.CreateEventCommentRequest;
import com.eventsphere.eventsphere.interaction.dto.EventCommentResponse;
import com.eventsphere.eventsphere.interaction.dto.EventEngagementSummaryResponse;
import com.eventsphere.eventsphere.interaction.dto.UpdateEventCommentRequest;
import com.eventsphere.eventsphere.interaction.entity.EventComment;
import com.eventsphere.eventsphere.interaction.entity.EventLike;
import com.eventsphere.eventsphere.interaction.repository.EventCommentRepository;
import com.eventsphere.eventsphere.interaction.repository.EventLikeRepository;
import com.eventsphere.eventsphere.interaction.repository.EventShareRepository;
import com.eventsphere.eventsphere.interaction.service.EventInteractionService;
import com.eventsphere.eventsphere.notification.repository.NotificationRepository;
import com.eventsphere.eventsphere.user.entity.User;
import com.eventsphere.eventsphere.user.entity.UserRole;
import com.eventsphere.eventsphere.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EventInteractionTest {

    @Mock private EventLikeRepository likeRepository;
    @Mock private EventCommentRepository commentRepository;
    @Mock private EventShareRepository shareRepository;
    @Mock private EventBookmarkRepository bookmarkRepository;
    @Mock private BookmarkService bookmarkService;
    @Mock private EventService eventService;
    @Mock private UserRepository userRepository;
    @Mock private NotificationRepository notificationRepository;

    private EventInteractionService service;
    private UUID eventId;
    private UUID organizerId;
    private UUID userId;
    private Event publishedEvent;
    private User attendee;

    @BeforeEach
    void setUp() {
        service = new EventInteractionService(
                likeRepository,
                commentRepository,
                shareRepository,
                bookmarkRepository,
                bookmarkService,
                eventService,
                userRepository,
                notificationRepository
        );
        eventId = UUID.randomUUID();
        organizerId = UUID.randomUUID();
        userId = UUID.randomUUID();

        User organizer = new User();
        organizer.setId(organizerId);
        organizer.setFullName("Organizer User");
        organizer.setRole(UserRole.ORGANIZER);

        publishedEvent = new Event();
        publishedEvent.setId(eventId);
        publishedEvent.setTitle("Tech Expo");
        publishedEvent.setStatus(EventStatus.PUBLISHED);
        publishedEvent.setOrganizer(organizer);

        attendee = new User();
        attendee.setId(userId);
        attendee.setFullName("Attendee User");
        attendee.setRole(UserRole.ATTENDEE);
    }

    @Test
    void toggleLikeAddsAndRemovesReactionOnPublishedEvent() {
        when(eventService.loadEvent(eventId)).thenReturn(publishedEvent);
        when(userRepository.findById(userId)).thenReturn(Optional.of(attendee));
        when(likeRepository.findByUserIdAndEventId(userId, eventId)).thenReturn(Optional.empty());
        when(likeRepository.saveAndFlush(any())).thenAnswer(inv -> inv.getArgument(0));
        when(likeRepository.countByEventId(eventId)).thenReturn(1L);
        when(likeRepository.existsByUserIdAndEventId(userId, eventId)).thenReturn(true);

        EventEngagementSummaryResponse liked = service.toggleLike(userId, eventId);
        assertTrue(liked.likedByMe());
        assertEquals(1L, liked.likesCount());
        verify(likeRepository).saveAndFlush(any(EventLike.class));

        EventLike existing = new EventLike();
        existing.setEvent(publishedEvent);
        existing.setUser(attendee);
        when(likeRepository.findByUserIdAndEventId(userId, eventId)).thenReturn(Optional.of(existing));
        when(likeRepository.countByEventId(eventId)).thenReturn(0L);
        when(likeRepository.existsByUserIdAndEventId(userId, eventId)).thenReturn(false);

        EventEngagementSummaryResponse unliked = service.toggleLike(userId, eventId);
        assertFalse(unliked.likedByMe());
        assertEquals(0L, unliked.likesCount());
        verify(likeRepository).delete(existing);
    }

    @Test
    void draftEventRejectsLikesAndComments() {
        publishedEvent.setStatus(EventStatus.DRAFT);
        when(eventService.loadEvent(eventId)).thenReturn(publishedEvent);

        assertThrows(BadRequestException.class, () -> service.toggleLike(userId, eventId));
        assertThrows(BadRequestException.class, () ->
                service.addComment(userId, eventId, new CreateEventCommentRequest(null, "Hello")));
    }

    @Test
    void toggleSaveDelegatesToBookmarkServiceAndReturnsUpdatedSummary() {
        when(eventService.loadEvent(eventId)).thenReturn(publishedEvent);
        when(bookmarkRepository.existsByUserIdAndEventId(userId, eventId)).thenReturn(false, true);
        when(bookmarkService.bookmarkEvent(userId, eventId))
                .thenReturn(new BookmarkStatusResponse(eventId, true, 5L));
        when(bookmarkRepository.countByEventId(eventId)).thenReturn(5L);

        EventEngagementSummaryResponse summary = service.toggleSave(userId, eventId);
        assertTrue(summary.savedByMe());
        assertEquals(5L, summary.savesCount());
        verify(bookmarkService).bookmarkEvent(userId, eventId);
    }

    @Test
    void shareRecordsGuestAndAuthenticatedChannels() {
        when(eventService.loadEvent(eventId)).thenReturn(publishedEvent);
        when(shareRepository.countByEventId(eventId)).thenReturn(4L);

        EventEngagementSummaryResponse res = service.recordShare(null, eventId, "whatsapp");
        assertEquals(4L, res.sharesCount());
        verify(shareRepository).saveAndFlush(any());
    }

    @Test
    void commentsSupportCreateEditAndPermissions() {
        when(eventService.loadEvent(eventId)).thenReturn(publishedEvent);
        when(userRepository.findById(userId)).thenReturn(Optional.of(attendee));
        when(commentRepository.saveAndFlush(any())).thenAnswer(inv -> {
            EventComment c = inv.getArgument(0);
            if (c.getId() == null) {
                c.setId(UUID.randomUUID());
            }
            return c;
        });

        EventCommentResponse created = service.addComment(
                userId,
                eventId,
                new CreateEventCommentRequest(null, "  Excited to attend!  ")
        );
        assertEquals("Excited to attend!", created.content());
        assertFalse(created.organizerAuthor());
        verify(notificationRepository).save(any());

        EventComment stored = new EventComment();
        stored.setId(created.id());
        stored.setEvent(publishedEvent);
        stored.setUser(attendee);
        stored.setContent("Excited to attend!");

        when(commentRepository.findByIdAndEventId(created.id(), eventId)).thenReturn(Optional.of(stored));
        EventCommentResponse edited = service.editComment(userId, eventId, created.id(), new UpdateEventCommentRequest("Updated comment"));
        assertTrue(edited.edited());
        assertEquals("Updated comment", edited.content());

        UUID strangerId = UUID.randomUUID();
        assertThrows(ForbiddenException.class, () ->
                service.deleteComment(strangerId, false, eventId, created.id()));

        service.deleteComment(organizerId, false, eventId, created.id());
        verify(commentRepository).delete(stored);
    }
}
