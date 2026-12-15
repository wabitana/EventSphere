package com.eventsphere.eventsphere.ticket.controller;

import com.eventsphere.eventsphere.common.dto.ApiResponse;
import com.eventsphere.eventsphere.ticket.dto.TicketTypeResponse;
import com.eventsphere.eventsphere.ticket.service.TicketTypeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/events/{eventId}/tickets")
@Tag(name = "Public Tickets", description = "Public ticket tier discovery for published events")
public class PublicTicketController {

    private final TicketTypeService ticketTypeService;

    public PublicTicketController(TicketTypeService ticketTypeService) {
        this.ticketTypeService = ticketTypeService;
    }

    @GetMapping
    @Operation(summary = "List active ticket types for a published event")
    public ResponseEntity<ApiResponse<List<TicketTypeResponse>>> listEventTickets(@PathVariable UUID eventId) {
        return ResponseEntity.ok(ApiResponse.ok(ticketTypeService.listPublicTicketTypes(eventId)));
    }
}
