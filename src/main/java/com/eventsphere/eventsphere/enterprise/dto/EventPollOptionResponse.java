package com.eventsphere.eventsphere.enterprise.dto;

import java.util.UUID;

public record EventPollOptionResponse(
        UUID id,
        String label,
        long votesCount,
        double percentage
) {
}
