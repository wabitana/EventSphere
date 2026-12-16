package com.eventsphere.eventsphere.event.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record EventExpenseResponse(
        UUID id,
        UUID eventId,
        String title,
        String category,
        BigDecimal amount,
        String currency,
        String notes,
        Instant incurredAt
) {
}
