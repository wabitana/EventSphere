package com.eventsphere.eventsphere.interaction.controller;

import com.eventsphere.eventsphere.auth.security.SecurityUtils;
import com.eventsphere.eventsphere.auth.security.UserPrincipal;
import com.eventsphere.eventsphere.common.dto.ApiResponse;
import com.eventsphere.eventsphere.common.dto.PagedResponse;
import com.eventsphere.eventsphere.interaction.dto.BatchEngagementRequest;
import com.eventsphere.eventsphere.interaction.dto.CreateEventCommentRequest;
import com.eventsphere.eventsphere.interaction.dto.EventCommentResponse;
import com.eventsphere.eventsphere.interaction.dto.EventEngagementSummaryResponse;
import com.eventsphere.eventsphere.interaction.dto.RecordShareRequest;
import com.eventsphere.eventsphere.interaction.dto.UpdateEventCommentRequest;
import com.eventsphere.eventsphere.interaction.service.EventInteractionService;
import com.eventsphere.eventsphere.user.entity.UserRole;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/events")
@Tag(name = "Event Social Interactions", description = "Likes, shares, comments/replies, and saved bookmarks on posted events")
public class EventInteractionController {

    private final EventInteractionService interactionService;

    public EventInteractionController(EventInteractionService interactionService) {
        this.interactionService = interactionService;
    }

    @PostMapping("/interactions/batch")
    @Operation(summary = "Fetch like/comment/share/save counts and current user states for up to 50 events")
    public ResponseEntity<ApiResponse<Map<UUID, EventEngagementSummaryResponse>>> batchSummaries(
            @Valid @RequestBody BatchEngagementRequest request
    ) {
        UUID optionalUserId = SecurityUtils.findCurrentPrincipal().map(UserPrincipal::getId).orElse(null);
        return ResponseEntity.ok(ApiResponse.ok(
                interactionService.getBatchSummaries(request.eventIds(), optionalUserId)
        ));
    }

    @GetMapping("/{eventId}/interactions")
    @Operation(summary = "Get engagement counts (likes, comments, shares, saves) for an event")
    public ResponseEntity<ApiResponse<EventEngagementSummaryResponse>> summary(@PathVariable UUID eventId) {
        UUID optionalUserId = SecurityUtils.findCurrentPrincipal().map(UserPrincipal::getId).orElse(null);
        return ResponseEntity.ok(ApiResponse.ok(interactionService.getSummary(eventId, optionalUserId)));
    }

    @PostMapping("/{eventId}/interactions/like/toggle")
    @Operation(summary = "Toggle like on a posted event")
    public ResponseEntity<ApiResponse<EventEngagementSummaryResponse>> toggleLike(@PathVariable UUID eventId) {
        UUID userId = SecurityUtils.currentUserId();
        return ResponseEntity.ok(ApiResponse.ok(
                "Event reaction updated",
                interactionService.toggleLike(userId, eventId)
        ));
    }

    @PostMapping("/{eventId}/interactions/save/toggle")
    @Operation(summary = "Toggle saved bookmark on a posted event")
    public ResponseEntity<ApiResponse<EventEngagementSummaryResponse>> toggleSave(@PathVariable UUID eventId) {
        UUID userId = SecurityUtils.currentUserId();
        return ResponseEntity.ok(ApiResponse.ok(
                "Event save status updated",
                interactionService.toggleSave(userId, eventId)
        ));
    }

    @PostMapping("/{eventId}/interactions/share")
    @Operation(summary = "Record an event share across social channels or copy link")
    public ResponseEntity<ApiResponse<EventEngagementSummaryResponse>> share(
            @PathVariable UUID eventId,
            @Valid @RequestBody(required = false) RecordShareRequest request
    ) {
        UUID optionalUserId = SecurityUtils.findCurrentPrincipal().map(UserPrincipal::getId).orElse(null);
        String channel = request != null ? request.channel() : "COPY_LINK";
        return ResponseEntity.ok(ApiResponse.ok(
                "Share recorded",
                interactionService.recordShare(optionalUserId, eventId, channel)
        ));
    }

    @GetMapping("/{eventId}/interactions/comments")
    @Operation(summary = "List public comments and replies on a posted event")
    public ResponseEntity<ApiResponse<PagedResponse<EventCommentResponse>>> listComments(
            @PathVariable UUID eventId,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(interactionService.listComments(eventId, pageable)));
    }

    @PostMapping("/{eventId}/interactions/comments")
    @Operation(summary = "Post a comment or reply on a posted event")
    public ResponseEntity<ApiResponse<EventCommentResponse>> addComment(
            @PathVariable UUID eventId,
            @Valid @RequestBody CreateEventCommentRequest request
    ) {
        UUID userId = SecurityUtils.currentUserId();
        EventCommentResponse created = interactionService.addComment(userId, eventId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Comment posted", created));
    }

    @PutMapping("/{eventId}/interactions/comments/{commentId}")
    @Operation(summary = "Edit your own comment on an event")
    public ResponseEntity<ApiResponse<EventCommentResponse>> editComment(
            @PathVariable UUID eventId,
            @PathVariable UUID commentId,
            @Valid @RequestBody UpdateEventCommentRequest request
    ) {
        UUID userId = SecurityUtils.currentUserId();
        return ResponseEntity.ok(ApiResponse.ok(
                "Comment updated",
                interactionService.editComment(userId, eventId, commentId, request)
        ));
    }

    @DeleteMapping("/{eventId}/interactions/comments/{commentId}")
    @Operation(summary = "Delete a comment (author, event organizer, or Super Admin)")
    public ResponseEntity<ApiResponse<Void>> deleteComment(
            @PathVariable UUID eventId,
            @PathVariable UUID commentId
    ) {
        UserPrincipal principal = SecurityUtils.currentPrincipal();
        boolean isAdmin = principal.getRole() == UserRole.SUPER_ADMIN;
        interactionService.deleteComment(principal.getId(), isAdmin, eventId, commentId);
        return ResponseEntity.ok(ApiResponse.ok("Comment deleted", null));
    }
}
