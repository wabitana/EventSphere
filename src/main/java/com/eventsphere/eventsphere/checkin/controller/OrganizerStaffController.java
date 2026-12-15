package com.eventsphere.eventsphere.checkin.controller;

import com.eventsphere.eventsphere.auth.security.SecurityUtils;
import com.eventsphere.eventsphere.checkin.dto.AssignStaffRequest;
import com.eventsphere.eventsphere.checkin.dto.StaffAssignmentResponse;
import com.eventsphere.eventsphere.checkin.service.StaffAssignmentService;
import com.eventsphere.eventsphere.common.dto.ApiResponse;
import com.eventsphere.eventsphere.common.dto.PagedResponse;
import com.eventsphere.eventsphere.ticket.dto.IssuedTicketResponse;
import com.eventsphere.eventsphere.ticket.service.IssuedTicketService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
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
@RequestMapping("/api/v1/organizer/events/{eventId}")
@PreAuthorize("hasRole('ORGANIZER')")
@Tag(name = "Organizer Staff & Attendees", description = "Organizer staff assignment and event attendee tickets")
public class OrganizerStaffController {

    private final StaffAssignmentService staffAssignmentService;
    private final IssuedTicketService issuedTicketService;

    public OrganizerStaffController(
            StaffAssignmentService staffAssignmentService,
            IssuedTicketService issuedTicketService
    ) {
        this.staffAssignmentService = staffAssignmentService;
        this.issuedTicketService = issuedTicketService;
    }

    @GetMapping("/staff")
    @Operation(summary = "List event staff assignments")
    public ResponseEntity<ApiResponse<List<StaffAssignmentResponse>>> listStaff(@PathVariable UUID eventId) {
        return ResponseEntity.ok(ApiResponse.ok(
                staffAssignmentService.listEventStaff(SecurityUtils.currentUserId(), eventId)
        ));
    }

    @PostMapping("/staff")
    @Operation(summary = "Assign or provision an EVENT_STAFF user for an owned event")
    public ResponseEntity<ApiResponse<StaffAssignmentResponse>> assignStaff(
            @PathVariable UUID eventId,
            @Valid @RequestBody AssignStaffRequest request
    ) {
        StaffAssignmentResponse assigned = staffAssignmentService.assignStaff(
                SecurityUtils.currentUserId(), eventId, request
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Staff assigned", assigned));
    }

    @DeleteMapping("/staff/{staffUserId}")
    @Operation(summary = "Revoke an EVENT_STAFF assignment from an owned event")
    public ResponseEntity<ApiResponse<Void>> revokeStaff(
            @PathVariable UUID eventId,
            @PathVariable UUID staffUserId
    ) {
        staffAssignmentService.revokeStaff(SecurityUtils.currentUserId(), eventId, staffUserId);
        return ResponseEntity.ok(ApiResponse.ok("Staff assignment revoked", null));
    }

    @GetMapping("/attendees")
    @Operation(summary = "List issued tickets and attendees for an owned event")
    public ResponseEntity<ApiResponse<PagedResponse<IssuedTicketResponse>>> listAttendees(
            @PathVariable UUID eventId,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                issuedTicketService.listEventTicketsForOrganizer(SecurityUtils.currentUserId(), eventId, pageable)
        ));
    }
}
