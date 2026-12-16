package com.eventsphere.eventsphere.booking.dto;

import com.eventsphere.eventsphere.booking.entity.BookingStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record BookingDetailResponse(
        UUID id,
        String bookingReference,
        UUID attendeeId,
        String attendeeEmail,
        String attendeeName,
        UUID eventId,
        String eventTitle,
        String eventSlug,
        Instant eventStartAt,
        String eventTimezone,
        BookingStatus status,
        BigDecimal grossAmount,
        BigDecimal platformFeeAmount,
        BigDecimal netAmount,
        String promoCode,
        BigDecimal discountAmount,
        String currency,
        Instant expiresAt,
        Instant confirmedAt,
        Instant cancelledAt,
        String cancellationReason,
        List<BookingItemResponse> items,
        Instant createdAt
) {
    public BookingDetailResponse(
            UUID id,
            String bookingReference,
            UUID attendeeId,
            String attendeeEmail,
            String attendeeName,
            UUID eventId,
            String eventTitle,
            String eventSlug,
            Instant eventStartAt,
            String eventTimezone,
            BookingStatus status,
            BigDecimal grossAmount,
            BigDecimal platformFeeAmount,
            BigDecimal netAmount,
            String currency,
            Instant expiresAt,
            Instant confirmedAt,
            Instant cancelledAt,
            String cancellationReason,
            List<BookingItemResponse> items,
            Instant createdAt
    ) {
        this(
                id, bookingReference, attendeeId, attendeeEmail, attendeeName,
                eventId, eventTitle, eventSlug, eventStartAt, eventTimezone,
                status, grossAmount, platformFeeAmount, netAmount,
                null, BigDecimal.ZERO, currency,
                expiresAt, confirmedAt, cancelledAt, cancellationReason, items, createdAt
        );
    }
}
