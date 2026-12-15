package com.eventsphere.eventsphere.event.controller;

import com.eventsphere.eventsphere.common.dto.ApiResponse;
import com.eventsphere.eventsphere.common.dto.PagedResponse;
import com.eventsphere.eventsphere.event.dto.EventDetailResponse;
import com.eventsphere.eventsphere.event.dto.EventFilterRequest;
import com.eventsphere.eventsphere.event.dto.EventSummaryResponse;
import com.eventsphere.eventsphere.event.service.EventService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/events")
@Tag(name = "Events", description = "Public event discovery, search, and filtering")
public class PublicEventController {

    private final EventService eventService;

    public PublicEventController(EventService eventService) {
        this.eventService = eventService;
    }

    @GetMapping
    @Operation(summary = "Search and filter published events with pagination")
    public ResponseEntity<ApiResponse<PagedResponse<EventSummaryResponse>>> discoverEvents(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) UUID categoryId,
            @RequestParam(required = false) String categorySlug,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String country,
            @RequestParam(required = false) Instant startFrom,
            @RequestParam(required = false) Instant startTo,
            @RequestParam(required = false) BigDecimal minPrice,
            @RequestParam(required = false) BigDecimal maxPrice,
            @RequestParam(required = false) Boolean featured,
            @PageableDefault(size = 12, sort = "startAt", direction = Sort.Direction.ASC) Pageable pageable
    ) {
        EventFilterRequest filter = new EventFilterRequest(
                q, categoryId, categorySlug, city, country, startFrom, startTo, minPrice, maxPrice, featured
        );
        return ResponseEntity.ok(ApiResponse.ok(eventService.listPublicEvents(filter, pageable)));
    }

    @GetMapping("/featured")
    @Operation(summary = "List featured published events")
    public ResponseEntity<ApiResponse<PagedResponse<EventSummaryResponse>>> listFeatured(
            @PageableDefault(size = 6, sort = "startAt", direction = Sort.Direction.ASC) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(eventService.listFeaturedEvents(pageable)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get published event details by ID")
    public ResponseEntity<ApiResponse<EventDetailResponse>> getEvent(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(eventService.getPublicEventById(id)));
    }

    @GetMapping("/slug/{slug}")
    @Operation(summary = "Get published event details by slug")
    public ResponseEntity<ApiResponse<EventDetailResponse>> getEventBySlug(@PathVariable String slug) {
        return ResponseEntity.ok(ApiResponse.ok(eventService.getPublicEventBySlug(slug)));
    }
}
