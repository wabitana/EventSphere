package com.eventsphere.eventsphere.event.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;

public record EventExpenseRequest(
        @NotBlank(message = "Expense title is required")
        @Size(max = 200)
        String title,

        @NotBlank(message = "Category is required")
        @Size(max = 60)
        String category,

        @NotNull(message = "Amount is required")
        @DecimalMin(value = "0.00", message = "Amount cannot be negative")
        BigDecimal amount,

        @Size(max = 500)
        String notes,

        Instant incurredAt
) {
}
