package com.eventsphere.eventsphere.ticket.dto;

import com.eventsphere.eventsphere.ticket.entity.TicketCategoryType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;

public record UpdateTicketTypeRequest(
        @NotNull(message = "Ticket category type is required")
        TicketCategoryType categoryType,

        @NotBlank(message = "Ticket name is required")
        @Size(min = 2, max = 120)
        String name,

        @Size(max = 500)
        String description,

        @NotNull(message = "Price is required")
        @DecimalMin(value = "0.00", message = "Price cannot be negative")
        BigDecimal price,

        @Min(value = 1, message = "Total quantity must be at least 1")
        int totalQuantity,

        @NotNull(message = "Sale start time is required")
        Instant saleStartAt,

        @NotNull(message = "Sale end time is required")
        Instant saleEndAt,

        @Min(value = 1, message = "Maximum purchase quantity must be at least 1")
        int maxPerOrder,

        boolean active
) {
}
