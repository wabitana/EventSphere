package com.eventsphere.eventsphere.event.controller;

import com.eventsphere.eventsphere.auth.security.SecurityUtils;
import com.eventsphere.eventsphere.common.dto.ApiResponse;
import com.eventsphere.eventsphere.common.dto.PagedResponse;
import com.eventsphere.eventsphere.event.dto.CreateEventRequest;
import com.eventsphere.eventsphere.event.dto.EventDetailResponse;
import com.eventsphere.eventsphere.event.dto.EventSummaryResponse;
import com.eventsphere.eventsphere.event.dto.UpdateEventRequest;
import com.eventsphere.eventsphere.event.entity.EventStatus;
import com.eventsphere.eventsphere.event.service.EventService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/organizer/events")
@PreAuthorize("hasRole('ORGANIZER')")
@Tag(name = "Organizer Events", description = "Organizer event authoring and lifecycle management")
public class OrganizerEventController {

    private final EventService eventService;

    public OrganizerEventController(EventService eventService) {
        this.eventService = eventService;
    }

    @GetMapping
    @Operation(summary = "List events owned by the authenticated organizer")
    public ResponseEntity<ApiResponse<PagedResponse<EventSummaryResponse>>> listMyEvents(
            @RequestParam(required = false) EventStatus status,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                eventService.listOrganizerEvents(SecurityUtils.currentUserId(), status, pageable)
        ));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get details of an owned event")
    public ResponseEntity<ApiResponse<EventDetailResponse>> getMyEvent(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(
                eventService.getOrganizerEvent(SecurityUtils.currentUserId(), id)
        ));
    }

    @PostMapping
    @Operation(summary = "Create a new draft event")
    public ResponseEntity<ApiResponse<EventDetailResponse>> createEvent(
            @Valid @RequestBody CreateEventRequest request
    ) {
        EventDetailResponse created = eventService.createEvent(SecurityUtils.currentUserId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Draft event created", created));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Update an owned event")
    public ResponseEntity<ApiResponse<EventDetailResponse>> updateEvent(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateEventRequest request
    ) {
        EventDetailResponse updated = eventService.updateEvent(SecurityUtils.currentUserId(), id, request);
        return ResponseEntity.ok(ApiResponse.ok("Event updated", updated));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Delete an owned draft event")
    public ResponseEntity<ApiResponse<Void>> deleteDraftEvent(@PathVariable UUID id) {
        eventService.deleteDraftEvent(SecurityUtils.currentUserId(), id);
        return ResponseEntity.ok(ApiResponse.ok("Draft event deleted", null));
    }

    @PostMapping("/{id}/submit")
    @Operation(summary = "Submit a draft or rejected event for administrative approval")
    public ResponseEntity<ApiResponse<EventDetailResponse>> submitForApproval(@PathVariable UUID id) {
        EventDetailResponse submitted = eventService.submitForApproval(SecurityUtils.currentUserId(), id);
        return ResponseEntity.ok(ApiResponse.ok("Event submitted for approval", submitted));
    }

    @PostMapping("/{id}/publish")
    @Operation(summary = "Publish an admin-approved event")
    public ResponseEntity<ApiResponse<EventDetailResponse>> publishEvent(@PathVariable UUID id) {
        EventDetailResponse published = eventService.publishApprovedEvent(SecurityUtils.currentUserId(), id);
        return ResponseEntity.ok(ApiResponse.ok("Event published", published));
    }

    @PostMapping("/{id}/cancel")
    @Operation(summary = "Cancel an owned event")
    public ResponseEntity<ApiResponse<EventDetailResponse>> cancelEvent(@PathVariable UUID id) {
        EventDetailResponse cancelled = eventService.cancelEvent(SecurityUtils.currentUserId(), id);
        return ResponseEntity.ok(ApiResponse.ok("Event cancelled", cancelled));
    }
}
