package com.eventsphere.eventsphere.enterprise.dto;

import java.util.UUID;

public record EventSponsorResponse(
        UUID id,
        UUID eventId,
        String name,
        String tier,
        String logoUrl,
        String websiteUrl,
        String tagline,
        int sortOrder
) {
}
