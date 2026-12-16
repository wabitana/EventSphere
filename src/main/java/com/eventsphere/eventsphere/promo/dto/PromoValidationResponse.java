package com.eventsphere.eventsphere.promo.dto;

import com.eventsphere.eventsphere.promo.entity.PromoDiscountType;

import java.math.BigDecimal;

public record PromoValidationResponse(
        boolean valid,
        String code,
        PromoDiscountType discountType,
        BigDecimal discountValue,
        BigDecimal estimatedDiscount,
        String message
) {
}
