package com.eventsphere.eventsphere.booking.controller;

import com.eventsphere.eventsphere.booking.dto.BookingDetailResponse;
import com.eventsphere.eventsphere.booking.dto.BookingSummaryResponse;
import com.eventsphere.eventsphere.booking.service.BookingService;
import com.eventsphere.eventsphere.common.dto.ApiResponse;
import com.eventsphere.eventsphere.common.dto.PagedResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/bookings")
@PreAuthorize("hasRole('SUPER_ADMIN')")
@Tag(name = "Admin Bookings", description = "Super Admin booking oversight and cancellation")
public class AdminBookingController {

    private final BookingService bookingService;

    public AdminBookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @GetMapping
    @Operation(summary = "List all bookings across the platform")
    public ResponseEntity<ApiResponse<PagedResponse<BookingSummaryResponse>>> listAll(
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(bookingService.listAllBookingsForAdmin(pageable)));
    }

    @PostMapping("/{bookingId}/cancel")
    @Operation(summary = "Cancel a booking as Super Admin and release reserved inventory")
    public ResponseEntity<ApiResponse<BookingDetailResponse>> cancel(
            @PathVariable UUID bookingId,
            @RequestBody(required = false) Map<String, String> body
    ) {
        String reason = body != null ? body.getOrDefault("reason", "Cancelled by platform administration") : "Cancelled by platform administration";
        return ResponseEntity.ok(ApiResponse.ok("Booking cancelled", bookingService.cancelBookingAsAdmin(bookingId, reason)));
    }
}
