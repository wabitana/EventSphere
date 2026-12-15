package com.eventsphere.eventsphere.booking.dto;

import com.eventsphere.eventsphere.booking.entity.BookingStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record BookingSummaryResponse(
        UUID id,
        String bookingReference,
        UUID eventId,
        String eventTitle,
        Instant eventStartAt,
        BookingStatus status,
        BigDecimal grossAmount,
        BigDecimal platformFeeAmount,
        BigDecimal netAmount,
        String currency,
        Instant expiresAt,
        Instant confirmedAt,
        Instant createdAt
) {
}
