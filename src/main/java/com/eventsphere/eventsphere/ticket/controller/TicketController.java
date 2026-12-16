package com.eventsphere.eventsphere.ticket.controller;

import com.eventsphere.eventsphere.auth.security.SecurityUtils;
import com.eventsphere.eventsphere.common.dto.ApiResponse;
import com.eventsphere.eventsphere.common.dto.PagedResponse;
import com.eventsphere.eventsphere.ticket.dto.IssuedTicketResponse;
import com.eventsphere.eventsphere.ticket.dto.TicketTransferResponse;
import com.eventsphere.eventsphere.ticket.dto.TransferTicketRequest;
import com.eventsphere.eventsphere.ticket.service.IssuedTicketService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/tickets")
@Tag(name = "Digital Tickets", description = "Attendee digital ticket retrieval and QR code download")
public class TicketController {

    private final IssuedTicketService issuedTicketService;

    public TicketController(IssuedTicketService issuedTicketService) {
        this.issuedTicketService = issuedTicketService;
    }

    @GetMapping("/me")
    @Operation(summary = "List digital tickets owned by the authenticated attendee")
    public ResponseEntity<ApiResponse<PagedResponse<IssuedTicketResponse>>> myTickets(
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                issuedTicketService.listMyTickets(SecurityUtils.currentUserId(), pageable)
        ));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a digital ticket owned by the authenticated attendee")
    public ResponseEntity<ApiResponse<IssuedTicketResponse>> getTicket(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(
                issuedTicketService.getMyTicket(SecurityUtils.currentUserId(), id)
        ));
    }

    @GetMapping(value = "/{id}/qr", produces = MediaType.IMAGE_PNG_VALUE)
    @Operation(summary = "Download PNG QR code for an owned digital ticket")
    public ResponseEntity<byte[]> downloadQr(@PathVariable UUID id) {
        IssuedTicketService.QrTicketDownload qr = issuedTicketService.getMyTicketQrPng(SecurityUtils.currentUserId(), id);
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_PNG)
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename("ticket-" + qr.ticketSerial() + ".png").build().toString()
                )
                .body(qr.pngBytes());
    }

    @PostMapping("/{id}/transfer")
    @Operation(summary = "Transfer a valid unused digital ticket to another active user with fresh QR generation")
    public ResponseEntity<ApiResponse<TicketTransferResponse>> transfer(
            @PathVariable UUID id,
            @Valid @RequestBody TransferTicketRequest request
    ) {
        TicketTransferResponse result = issuedTicketService.transferTicket(
                SecurityUtils.currentUserId(), id, request.recipientEmail()
        );
        return ResponseEntity.ok(ApiResponse.ok("Ticket transferred successfully", result));
    }

    @PostMapping("/{id}/resend-email")
    @Operation(summary = "Resend digital ticket pass notification & email to owner")
    public ResponseEntity<ApiResponse<Void>> resendEmail(@PathVariable UUID id) {
        issuedTicketService.resendTicketPassEmail(SecurityUtils.currentUserId(), false, id);
        return ResponseEntity.ok(ApiResponse.ok("Ticket pass email dispatched", null));
    }

    @PostMapping("/{id}/organizer-resend")
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "Resend digital ticket pass notification & email to an attendee of an owned event")
    public ResponseEntity<ApiResponse<Void>> organizerResendEmail(@PathVariable UUID id) {
        issuedTicketService.resendTicketPassEmail(SecurityUtils.currentUserId(), true, id);
        return ResponseEntity.ok(ApiResponse.ok("Attendee ticket pass email dispatched", null));
    }
}
