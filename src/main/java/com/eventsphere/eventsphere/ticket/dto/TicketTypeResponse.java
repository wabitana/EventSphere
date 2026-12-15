package com.eventsphere.eventsphere.ticket.dto;

import com.eventsphere.eventsphere.ticket.entity.TicketCategoryType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record TicketTypeResponse(
        UUID id,
        UUID eventId,
        TicketCategoryType categoryType,
        String name,
        String description,
        BigDecimal price,
        String currency,
        int totalQuantity,
        int availableQuantity,
        int soldQuantity,
        Instant saleStartAt,
        Instant saleEndAt,
        int maxPerOrder,
        boolean active
) {
}
