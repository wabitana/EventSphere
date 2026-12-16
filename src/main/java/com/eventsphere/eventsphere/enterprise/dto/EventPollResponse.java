package com.eventsphere.eventsphere.enterprise.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record EventPollResponse(
        UUID id,
        UUID eventId,
        String question,
        boolean active,
        long totalVotes,
        UUID myVotedOptionId,
        Instant createdAt,
        List<EventPollOptionResponse> options
) {
}
