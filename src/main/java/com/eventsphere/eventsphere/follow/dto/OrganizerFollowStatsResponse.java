package com.eventsphere.eventsphere.follow.dto;

import java.util.UUID;

public record OrganizerFollowStatsResponse(
        UUID organizerId,
        String organizerName,
        long followersCount,
        boolean following
) {
}
