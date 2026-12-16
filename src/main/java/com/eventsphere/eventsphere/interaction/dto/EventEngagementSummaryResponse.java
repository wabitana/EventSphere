package com.eventsphere.eventsphere.interaction.dto;

import java.util.UUID;

public record EventEngagementSummaryResponse(
        UUID eventId,
        long likesCount,
        boolean likedByMe,
        long commentsCount,
        long sharesCount,
        long savesCount,
        boolean savedByMe
) {
}
