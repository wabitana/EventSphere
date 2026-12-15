package com.eventsphere.eventsphere.venue.controller;

import com.eventsphere.eventsphere.auth.security.SecurityUtils;
import com.eventsphere.eventsphere.auth.security.UserPrincipal;
import com.eventsphere.eventsphere.common.dto.ApiResponse;
import com.eventsphere.eventsphere.common.dto.PagedResponse;
import com.eventsphere.eventsphere.venue.dto.CreateVenueRequest;
import com.eventsphere.eventsphere.venue.dto.UpdateVenueRequest;
import com.eventsphere.eventsphere.venue.dto.VenueResponse;
import com.eventsphere.eventsphere.venue.service.VenueService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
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
@RequestMapping("/api/v1/venues")
@Tag(name = "Venues", description = "Venue discovery and management")
public class VenueController {

    private final VenueService venueService;

    public VenueController(VenueService venueService) {
        this.venueService = venueService;
    }

    @GetMapping
    @Operation(summary = "List venues with optional city filter")
    public ResponseEntity<ApiResponse<PagedResponse<VenueResponse>>> listVenues(
            @RequestParam(required = false) String city,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(venueService.listVenues(city, pageable)));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get venue details by ID")
    public ResponseEntity<ApiResponse<VenueResponse>> getVenue(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(venueService.getVenue(id)));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ORGANIZER', 'SUPER_ADMIN')")
    @Operation(summary = "Create a venue")
    public ResponseEntity<ApiResponse<VenueResponse>> createVenue(@Valid @RequestBody CreateVenueRequest request) {
        VenueResponse created = venueService.createVenue(SecurityUtils.currentUserId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Venue created", created));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'SUPER_ADMIN')")
    @Operation(summary = "Update a venue owned by the caller or any venue as Super Admin")
    public ResponseEntity<ApiResponse<VenueResponse>> updateVenue(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateVenueRequest request
    ) {
        UserPrincipal principal = SecurityUtils.currentPrincipal();
        VenueResponse updated = venueService.updateVenue(principal.getId(), principal.getRole(), id, request);
        return ResponseEntity.ok(ApiResponse.ok("Venue updated", updated));
    }
}
