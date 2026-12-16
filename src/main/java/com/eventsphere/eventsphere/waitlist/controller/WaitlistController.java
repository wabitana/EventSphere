package com.eventsphere.eventsphere.waitlist.controller;

import com.eventsphere.eventsphere.auth.security.SecurityUtils;
import com.eventsphere.eventsphere.auth.security.UserPrincipal;
import com.eventsphere.eventsphere.common.dto.ApiResponse;
import com.eventsphere.eventsphere.waitlist.dto.JoinWaitlistRequest;
import com.eventsphere.eventsphere.waitlist.dto.WaitlistEntryResponse;
import com.eventsphere.eventsphere.waitlist.service.WaitlistService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Waitlist", description = "Sold-out ticket waitlist registration and organizer roster")
public class WaitlistController {

    private final WaitlistService waitlistService;

    public WaitlistController(WaitlistService waitlistService) {
        this.waitlistService = waitlistService;
    }

    @PostMapping("/waitlist")
    @Operation(summary = "Join waitlist for a sold-out ticket tier")
    public ResponseEntity<ApiResponse<WaitlistEntryResponse>> join(@Valid @RequestBody JoinWaitlistRequest request) {
        UserPrincipal principal = SecurityUtils.currentPrincipal();
        return ResponseEntity.ok(ApiResponse.ok("Added to waitlist", waitlistService.joinWaitlist(principal.getId(), request)));
    }

    @DeleteMapping("/waitlist/tiers/{ticketTypeId}")
    @Operation(summary = "Leave waitlist for a ticket tier")
    public ResponseEntity<ApiResponse<Void>> leave(@PathVariable UUID ticketTypeId) {
        UserPrincipal principal = SecurityUtils.currentPrincipal();
        waitlistService.leaveWaitlist(principal.getId(), ticketTypeId);
        return ResponseEntity.ok(ApiResponse.ok("Removed from waitlist", null));
    }

    @GetMapping("/waitlist/me")
    @Operation(summary = "List authenticated user's active waitlist entries")
    public ResponseEntity<ApiResponse<List<WaitlistEntryResponse>>> myWaitlist() {
        UserPrincipal principal = SecurityUtils.currentPrincipal();
        return ResponseEntity.ok(ApiResponse.ok(waitlistService.listMyWaitlist(principal.getId())));
    }

    @GetMapping("/organizer/events/{eventId}/waitlist")
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "List waitlist entries for an organizer-owned event")
    public ResponseEntity<ApiResponse<List<WaitlistEntryResponse>>> organizerWaitlist(@PathVariable UUID eventId) {
        UserPrincipal principal = SecurityUtils.currentPrincipal();
        return ResponseEntity.ok(ApiResponse.ok(waitlistService.listOrganizerEventWaitlist(principal.getId(), eventId)));
    }
}
