package com.eventsphere.eventsphere.promo.dto;

import com.eventsphere.eventsphere.promo.entity.PromoDiscountType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PromoCodeResponse(
        UUID id,
        UUID eventId,
        String code,
        PromoDiscountType discountType,
        BigDecimal discountValue,
        int maxUses,
        int usedCount,
        Instant validUntil,
        boolean active,
        Instant createdAt
) {
}
