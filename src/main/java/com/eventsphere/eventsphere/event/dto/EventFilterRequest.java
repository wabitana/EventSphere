package com.eventsphere.eventsphere.event.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record EventFilterRequest(
        String q,
        UUID categoryId,
        String categorySlug,
        String city,
        String country,
        Instant startFrom,
        Instant startTo,
        BigDecimal minPrice,
        BigDecimal maxPrice,
        Boolean featured
) {
}
