package com.eventsphere.eventsphere.event.dto;

import com.eventsphere.eventsphere.category.dto.CategoryResponse;
import com.eventsphere.eventsphere.event.entity.EventStatus;
import com.eventsphere.eventsphere.venue.dto.VenueResponse;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record EventSummaryResponse(
        UUID id,
        String title,
        String slug,
        String coverImageUrl,
        Instant startAt,
        Instant endAt,
        Instant registrationDeadline,
        String timezone,
        EventStatus status,
        boolean featured,
        boolean adminApproved,
        int totalCapacity,
        String currency,
        BigDecimal minTicketPrice,
        BigDecimal maxTicketPrice,
        CategoryResponse category,
        VenueResponse venue,
        UUID organizerId,
        String organizerName
) {
}
