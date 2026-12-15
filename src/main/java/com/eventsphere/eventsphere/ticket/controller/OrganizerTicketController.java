package com.eventsphere.eventsphere.ticket.controller;

import com.eventsphere.eventsphere.auth.security.SecurityUtils;
import com.eventsphere.eventsphere.common.dto.ApiResponse;
import com.eventsphere.eventsphere.ticket.dto.CreateTicketTypeRequest;
import com.eventsphere.eventsphere.ticket.dto.TicketTypeResponse;
import com.eventsphere.eventsphere.ticket.dto.UpdateTicketTypeRequest;
import com.eventsphere.eventsphere.ticket.dto.UpdateTicketTypeStatusRequest;
import com.eventsphere.eventsphere.ticket.service.TicketTypeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/organizer/events/{eventId}/tickets")
@PreAuthorize("hasRole('ORGANIZER')")
@Tag(name = "Organizer Tickets", description = "Organizer ticket tier and inventory management")
public class OrganizerTicketController {

    private final TicketTypeService ticketTypeService;

    public OrganizerTicketController(TicketTypeService ticketTypeService) {
        this.ticketTypeService = ticketTypeService;
    }

    @GetMapping
    @Operation(summary = "List all ticket types for an owned event")
    public ResponseEntity<ApiResponse<List<TicketTypeResponse>>> listTickets(@PathVariable UUID eventId) {
        return ResponseEntity.ok(ApiResponse.ok(
                ticketTypeService.listOrganizerTicketTypes(SecurityUtils.currentUserId(), eventId)
        ));
    }

    @PostMapping
    @Operation(summary = "Create a new ticket type for an owned event")
    public ResponseEntity<ApiResponse<TicketTypeResponse>> createTicketType(
            @PathVariable UUID eventId,
            @Valid @RequestBody CreateTicketTypeRequest request
    ) {
        TicketTypeResponse created = ticketTypeService.createTicketType(SecurityUtils.currentUserId(), eventId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok("Ticket type created", created));
    }

    @PutMapping("/{ticketTypeId}")
    @Operation(summary = "Update a ticket type for an owned event")
    public ResponseEntity<ApiResponse<TicketTypeResponse>> updateTicketType(
            @PathVariable UUID eventId,
            @PathVariable UUID ticketTypeId,
            @Valid @RequestBody UpdateTicketTypeRequest request
    ) {
        TicketTypeResponse updated = ticketTypeService.updateTicketType(
                SecurityUtils.currentUserId(), eventId, ticketTypeId, request
        );
        return ResponseEntity.ok(ApiResponse.ok("Ticket type updated", updated));
    }

    @PatchMapping("/{ticketTypeId}/status")
    @Operation(summary = "Activate or deactivate a ticket type")
    public ResponseEntity<ApiResponse<TicketTypeResponse>> updateStatus(
            @PathVariable UUID eventId,
            @PathVariable UUID ticketTypeId,
            @RequestBody UpdateTicketTypeStatusRequest request
    ) {
        TicketTypeResponse updated = ticketTypeService.updateTicketTypeStatus(
                SecurityUtils.currentUserId(), eventId, ticketTypeId, request.active()
        );
        return ResponseEntity.ok(ApiResponse.ok("Ticket type status updated", updated));
    }

    @DeleteMapping("/{ticketTypeId}")
    @Operation(summary = "Delete an unsold ticket type")
    public ResponseEntity<ApiResponse<Void>> deleteTicketType(
            @PathVariable UUID eventId,
            @PathVariable UUID ticketTypeId
    ) {
        ticketTypeService.deleteTicketType(SecurityUtils.currentUserId(), eventId, ticketTypeId);
        return ResponseEntity.ok(ApiResponse.ok("Ticket type deleted", null));
    }
}
