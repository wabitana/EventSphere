package com.eventsphere.eventsphere.booking.controller;

import com.eventsphere.eventsphere.auth.security.SecurityUtils;
import com.eventsphere.eventsphere.booking.dto.BookingDetailResponse;
import com.eventsphere.eventsphere.booking.dto.BookingSummaryResponse;
import com.eventsphere.eventsphere.booking.dto.CancelBookingRequest;
import com.eventsphere.eventsphere.booking.dto.CreateBookingRequest;
import com.eventsphere.eventsphere.booking.service.BookingService;
import com.eventsphere.eventsphere.common.dto.ApiResponse;
import com.eventsphere.eventsphere.common.dto.PagedResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/bookings")
@Tag(name = "Bookings", description = "Ticket reservations, booking history, and cancellations")
public class BookingController {

    private final BookingService bookingService;

    public BookingController(BookingService bookingService) {
        this.bookingService = bookingService;
    }

    @PostMapping
    @Operation(summary = "Create an idempotent ticket booking reservation")
    public ResponseEntity<ApiResponse<BookingDetailResponse>> createBooking(
            @Valid @RequestBody CreateBookingRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey
    ) {
        BookingDetailResponse created = bookingService.createBooking(
                SecurityUtils.currentUserId(),
                request,
                idempotencyKey
        );
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Booking created", created));
    }

    @GetMapping("/me")
    @Operation(summary = "List authenticated user's booking history")
    public ResponseEntity<ApiResponse<PagedResponse<BookingSummaryResponse>>> myBookings(
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                bookingService.listMyBookings(SecurityUtils.currentUserId(), pageable)
        ));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get details of a booking owned by the authenticated user")
    public ResponseEntity<ApiResponse<BookingDetailResponse>> getBooking(@PathVariable UUID id) {
        return ResponseEntity.ok(ApiResponse.ok(
                bookingService.getMyBooking(SecurityUtils.currentUserId(), id)
        ));
    }

    @PostMapping("/{id}/cancel")
    @Operation(summary = "Cancel a pending or free confirmed booking owned by the user")
    public ResponseEntity<ApiResponse<BookingDetailResponse>> cancelBooking(
            @PathVariable UUID id,
            @Valid @RequestBody(required = false) CancelBookingRequest request
    ) {
        String reason = request != null ? request.reason() : null;
        BookingDetailResponse cancelled = bookingService.cancelMyBooking(
                SecurityUtils.currentUserId(),
                id,
                reason
        );
        return ResponseEntity.ok(ApiResponse.ok("Booking cancelled", cancelled));
    }
}
