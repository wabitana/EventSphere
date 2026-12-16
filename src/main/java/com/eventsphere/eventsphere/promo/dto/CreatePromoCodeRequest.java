package com.eventsphere.eventsphere.promo.dto;

import com.eventsphere.eventsphere.promo.entity.PromoDiscountType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;

public record CreatePromoCodeRequest(
        @NotBlank(message = "Promo code is required")
        @Size(min = 3, max = 40, message = "Promo code must be between 3 and 40 characters")
        String code,

        @NotNull(message = "Discount type is required")
        PromoDiscountType discountType,

        @NotNull(message = "Discount value is required")
        @DecimalMin(value = "0.01", message = "Discount value must be positive")
        BigDecimal discountValue,

        @Min(value = 1, message = "Max uses must be at least 1")
        int maxUses,

        Instant validUntil
) {
}
