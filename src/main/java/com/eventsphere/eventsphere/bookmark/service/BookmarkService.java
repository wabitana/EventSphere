package com.eventsphere.eventsphere.bookmark.service;

import com.eventsphere.eventsphere.bookmark.dto.BookmarkStatusResponse;
import com.eventsphere.eventsphere.bookmark.entity.EventBookmark;
import com.eventsphere.eventsphere.bookmark.repository.EventBookmarkRepository;
import com.eventsphere.eventsphere.common.dto.PagedResponse;
import com.eventsphere.eventsphere.common.exception.ResourceNotFoundException;
import com.eventsphere.eventsphere.event.dto.EventSummaryResponse;
import com.eventsphere.eventsphere.event.entity.Event;
import com.eventsphere.eventsphere.event.service.EventService;
import com.eventsphere.eventsphere.user.entity.User;
import com.eventsphere.eventsphere.user.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class BookmarkService {

    private final EventBookmarkRepository bookmarkRepository;
    private final UserRepository userRepository;
    private final EventService eventService;

    public BookmarkService(
            EventBookmarkRepository bookmarkRepository,
            UserRepository userRepository,
            EventService eventService
    ) {
        this.bookmarkRepository = bookmarkRepository;
        this.userRepository = userRepository;
        this.eventService = eventService;
    }

    @Transactional
    public BookmarkStatusResponse bookmarkEvent(UUID userId, UUID eventId) {
        if (!bookmarkRepository.existsByUserIdAndEventId(userId, eventId)) {
            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("User not found"));
            Event event = eventService.loadEvent(eventId);
            EventBookmark bookmark = new EventBookmark();
            bookmark.setUser(user);
            bookmark.setEvent(event);
            bookmarkRepository.save(bookmark);
        }
        return new BookmarkStatusResponse(eventId, true, bookmarkRepository.countByEventId(eventId));
    }

    @Transactional
    public BookmarkStatusResponse unbookmarkEvent(UUID userId, UUID eventId) {
        bookmarkRepository.findByUserIdAndEventId(userId, eventId)
                .ifPresent(bookmarkRepository::delete);
        return new BookmarkStatusResponse(eventId, false, bookmarkRepository.countByEventId(eventId));
    }

    @Transactional(readOnly = true)
    public BookmarkStatusResponse getStatus(UUID userId, UUID eventId) {
        boolean bookmarked = userId != null && bookmarkRepository.existsByUserIdAndEventId(userId, eventId);
        return new BookmarkStatusResponse(eventId, bookmarked, bookmarkRepository.countByEventId(eventId));
    }

    @Transactional(readOnly = true)
    public PagedResponse<EventSummaryResponse> listMyBookmarks(UUID userId, Pageable pageable) {
        Page<EventBookmark> page = bookmarkRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable);
        List<Event> events = page.getContent().stream().map(EventBookmark::getEvent).toList();
        Map<UUID, EventSummaryResponse> summaries = eventService.toSummaries(events).stream()
                .collect(Collectors.toMap(EventSummaryResponse::id, Function.identity(), (a, b) -> a));

        return new PagedResponse<>(
                events.stream().map(e -> summaries.get(e.getId())).toList(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements(),
                page.getTotalPages(),
                page.isLast()
        );
    }
}
