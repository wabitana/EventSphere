package com.eventsphere.eventsphere.venue.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record VenueResponse(
        UUID id,
        String name,
        String addressLine,
        String city,
        String country,
        String postalCode,
        BigDecimal latitude,
        BigDecimal longitude,
        int capacity,
        String timezone,
        UUID createdBy
) {
}
