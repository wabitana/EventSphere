package com.eventsphere.eventsphere.follow.dto;

import com.eventsphere.eventsphere.event.dto.EventSummaryResponse;

import java.util.List;
import java.util.UUID;

public record PublicOrganizerProfileResponse(
        UUID organizerId,
        String organizationName,
        String bio,
        String websiteUrl,
        String contactEmail,
        boolean verifiedOrganizer,
        long followersCount,
        boolean following,
        double averageRating,
        List<EventSummaryResponse> publishedEvents
) {
}
