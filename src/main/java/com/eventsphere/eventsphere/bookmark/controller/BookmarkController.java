package com.eventsphere.eventsphere.bookmark.controller;

import com.eventsphere.eventsphere.auth.security.SecurityUtils;
import com.eventsphere.eventsphere.auth.security.UserPrincipal;
import com.eventsphere.eventsphere.bookmark.dto.BookmarkStatusResponse;
import com.eventsphere.eventsphere.bookmark.service.BookmarkService;
import com.eventsphere.eventsphere.common.dto.ApiResponse;
import com.eventsphere.eventsphere.common.dto.PagedResponse;
import com.eventsphere.eventsphere.event.dto.EventSummaryResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/bookmarks")
@Tag(name = "Bookmarks", description = "Save and manage favorite events")
public class BookmarkController {

    private final BookmarkService bookmarkService;

    public BookmarkController(BookmarkService bookmarkService) {
        this.bookmarkService = bookmarkService;
    }

    @GetMapping("/me")
    @Operation(summary = "List saved/bookmarked events for the authenticated user")
    public ResponseEntity<ApiResponse<PagedResponse<EventSummaryResponse>>> myBookmarks(
            @PageableDefault(size = 12) Pageable pageable
    ) {
        UserPrincipal principal = SecurityUtils.currentPrincipal();
        return ResponseEntity.ok(ApiResponse.ok(bookmarkService.listMyBookmarks(principal.getId(), pageable)));
    }

    @GetMapping("/{eventId}")
    @Operation(summary = "Get bookmark status for an event")
    public ResponseEntity<ApiResponse<BookmarkStatusResponse>> status(@PathVariable UUID eventId) {
        UserPrincipal principal = SecurityUtils.currentPrincipal();
        return ResponseEntity.ok(ApiResponse.ok(bookmarkService.getStatus(principal.getId(), eventId)));
    }

    @PostMapping("/{eventId}")
    @Operation(summary = "Save an event to bookmarks")
    public ResponseEntity<ApiResponse<BookmarkStatusResponse>> add(@PathVariable UUID eventId) {
        UserPrincipal principal = SecurityUtils.currentPrincipal();
        return ResponseEntity.ok(ApiResponse.ok("Event saved", bookmarkService.bookmarkEvent(principal.getId(), eventId)));
    }

    @DeleteMapping("/{eventId}")
    @Operation(summary = "Remove an event from bookmarks")
    public ResponseEntity<ApiResponse<BookmarkStatusResponse>> remove(@PathVariable UUID eventId) {
        UserPrincipal principal = SecurityUtils.currentPrincipal();
        return ResponseEntity.ok(ApiResponse.ok("Bookmark removed", bookmarkService.unbookmarkEvent(principal.getId(), eventId)));
    }
}
