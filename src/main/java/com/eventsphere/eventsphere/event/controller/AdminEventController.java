package com.eventsphere.eventsphere.event.controller;

import com.eventsphere.eventsphere.auth.security.SecurityUtils;
import com.eventsphere.eventsphere.common.dto.ApiResponse;
import com.eventsphere.eventsphere.common.dto.PagedResponse;
import com.eventsphere.eventsphere.event.dto.EventDetailResponse;
import com.eventsphere.eventsphere.event.dto.EventSummaryResponse;
import com.eventsphere.eventsphere.event.dto.FeaturedToggleRequest;
import com.eventsphere.eventsphere.event.dto.RejectEventRequest;
import com.eventsphere.eventsphere.event.entity.EventStatus;
import com.eventsphere.eventsphere.event.service.EventService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/events")
@PreAuthorize("hasRole('SUPER_ADMIN')")
@Tag(name = "Admin Events", description = "Super Admin event moderation and featuring")
public class AdminEventController {

    private final EventService eventService;

    public AdminEventController(EventService eventService) {
        this.eventService = eventService;
    }

    @GetMapping
    @Operation(summary = "List platform events for moderation")
    public ResponseEntity<ApiResponse<PagedResponse<EventSummaryResponse>>> listEvents(
            @RequestParam(required = false) EventStatus status,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(eventService.listEventsForAdmin(status, pageable)));
    }

    @PostMapping("/{id}/approve")
    @Operation(summary = "Approve a submitted event (optionally publishing immediately)")
    public ResponseEntity<ApiResponse<EventDetailResponse>> approveEvent(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "true") boolean publishImmediately
    ) {
        EventDetailResponse approved = eventService.approveEvent(
                SecurityUtils.currentUserId(),
                id,
                publishImmediately
        );
        return ResponseEntity.ok(ApiResponse.ok("Event approved", approved));
    }

    @PostMapping("/{id}/reject")
    @Operation(summary = "Reject a submitted event with a reason")
    public ResponseEntity<ApiResponse<EventDetailResponse>> rejectEvent(
            @PathVariable UUID id,
            @Valid @RequestBody RejectEventRequest request
    ) {
        EventDetailResponse rejected = eventService.rejectEvent(
                SecurityUtils.currentUserId(),
                id,
                request.reason()
        );
        return ResponseEntity.ok(ApiResponse.ok("Event rejected", rejected));
    }

    @PatchMapping("/{id}/featured")
    @Operation(summary = "Mark or unmark a published event as featured")
    public ResponseEntity<ApiResponse<EventDetailResponse>> toggleFeatured(
            @PathVariable UUID id,
            @RequestBody FeaturedToggleRequest request
    ) {
        EventDetailResponse updated = eventService.setFeatured(id, request.featured());
        return ResponseEntity.ok(ApiResponse.ok("Featured status updated", updated));
    }
}
