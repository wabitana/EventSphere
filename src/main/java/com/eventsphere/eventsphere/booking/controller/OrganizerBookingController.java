package com.eventsphere.eventsphere.booking.controller;

import com.eventsphere.eventsphere.auth.security.SecurityUtils;
import com.eventsphere.eventsphere.booking.dto.BookingSummaryResponse;
import com.eventsphere.eventsphere.booking.service.BookingService;
import com.eventsphere.eventsphere.common.dto.ApiResponse;
import com.eventsphere.eventsphere.common.dto.PagedResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/organizer/events/{eventId}/bookings")
@PreAuthorize("hasRole('ORGANIZER')")
@Tag(name = "Organizer Bookings", description = "Organizer view of bookings for their events")
public class OrganizerBookingController {

    private final BookingService bookingService;

    public OrganizerBookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @GetMapping
    @Operation(summary = "List bookings for an owned event")
    public ResponseEntity<ApiResponse<PagedResponse<BookingSummaryResponse>>> listEventBookings(
            @PathVariable UUID eventId,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                bookingService.listOrganizerEventBookings(SecurityUtils.currentUserId(), eventId, pageable)
        ));
    }

    @GetMapping(value = "/export", produces = "text/csv")
    @Operation(summary = "Export bookings for an owned event to CSV")
    public ResponseEntity<byte[]> exportCsv(@PathVariable UUID eventId) {
        String csv = bookingService.exportOrganizerBookingsCsv(SecurityUtils.currentUserId(), eventId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("bookings-" + eventId + ".csv").build().toString()
                )
                .body(csv.getBytes(StandardCharsets.UTF_8));
    }
}
