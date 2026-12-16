package com.eventsphere.eventsphere.enterprise.dto;

import java.util.UUID;

public record EventEnterpriseMetaSummary(
        UUID eventId,
        String eventFormat,
        String eventLanguage,
        long viewsCount
) {
}
