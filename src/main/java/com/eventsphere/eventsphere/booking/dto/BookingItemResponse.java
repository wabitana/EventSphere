package com.eventsphere.eventsphere.booking.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record BookingItemResponse(
        UUID id,
        UUID ticketTypeId,
        String ticketTypeName,
        int quantity,
        BigDecimal unitPrice,
        BigDecimal subtotal,
        String currency
) {
}
