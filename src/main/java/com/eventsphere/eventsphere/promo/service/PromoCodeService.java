package com.eventsphere.eventsphere.promo.service;

import com.eventsphere.eventsphere.common.exception.BadRequestException;
import com.eventsphere.eventsphere.common.exception.ConflictException;
import com.eventsphere.eventsphere.common.exception.ResourceNotFoundException;
import com.eventsphere.eventsphere.event.entity.Event;
import com.eventsphere.eventsphere.event.service.EventService;
import com.eventsphere.eventsphere.promo.dto.CreatePromoCodeRequest;
import com.eventsphere.eventsphere.promo.dto.PromoCodeResponse;
import com.eventsphere.eventsphere.promo.dto.PromoValidationResponse;
import com.eventsphere.eventsphere.promo.entity.PromoCode;
import com.eventsphere.eventsphere.promo.entity.PromoDiscountType;
import com.eventsphere.eventsphere.promo.repository.PromoCodeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class PromoCodeService {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final PromoCodeRepository promoCodeRepository;
    private final EventService eventService;

    public PromoCodeService(PromoCodeRepository promoCodeRepository, EventService eventService) {
        this.promoCodeRepository = promoCodeRepository;
        this.eventService = eventService;
    }

    @Transactional
    public PromoCodeResponse createPromoCode(UUID organizerId, UUID eventId, CreatePromoCodeRequest request) {
        Event event = eventService.loadOwnedEvent(organizerId, eventId);
        String normalizedCode = request.code().trim().toUpperCase(Locale.ROOT);

        if (request.discountType() == PromoDiscountType.PERCENTAGE
                && request.discountValue().compareTo(HUNDRED) > 0) {
            throw new BadRequestException("Percentage discount cannot exceed 100%");
        }
        if (promoCodeRepository.existsByEventIdAndCodeIgnoreCase(eventId, normalizedCode)) {
            throw new ConflictException("Promo code '" + normalizedCode + "' already exists for this event");
        }

        PromoCode promo = new PromoCode();
        promo.setEvent(event);
        promo.setCode(normalizedCode);
        promo.setDiscountType(request.discountType());
        promo.setDiscountValue(request.discountValue().setScale(4, RoundingMode.HALF_UP));
        promo.setMaxUses(request.maxUses());
        promo.setValidUntil(request.validUntil());
        promo.setActive(true);

        return toResponse(promoCodeRepository.save(promo));
    }

    @Transactional(readOnly = true)
    public List<PromoCodeResponse> listEventPromos(UUID organizerId, UUID eventId) {
        eventService.loadOwnedEvent(organizerId, eventId);
        return promoCodeRepository.findByEventIdOrderByCreatedAtDesc(eventId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public PromoCodeResponse setPromoActive(UUID organizerId, UUID eventId, UUID promoId, boolean active) {
        eventService.loadOwnedEvent(organizerId, eventId);
        PromoCode promo = promoCodeRepository.findById(promoId)
                .orElseThrow(() -> new ResourceNotFoundException("Promo code not found"));
        if (!promo.getEvent().getId().equals(eventId)) {
            throw new BadRequestException("Promo code does not belong to this event");
        }
        promo.setActive(active);
        return toResponse(promoCodeRepository.save(promo));
    }

    @Transactional(readOnly = true)
    public PromoValidationResponse validatePromo(UUID eventId, String rawCode, BigDecimal subtotal) {
        String code = rawCode == null ? "" : rawCode.trim().toUpperCase(Locale.ROOT);
        if (code.isBlank()) {
            return new PromoValidationResponse(false, "", null, null, BigDecimal.ZERO, "Enter a promo code");
        }

        PromoCode promo = promoCodeRepository.findByEventIdAndCodeIgnoreCase(eventId, code).orElse(null);
        if (promo == null) {
            return new PromoValidationResponse(false, code, null, null, BigDecimal.ZERO, "Promo code not found");
        }
        String invalidReason = checkUsability(promo, Instant.now());
        if (invalidReason != null) {
            return new PromoValidationResponse(false, promo.getCode(), promo.getDiscountType(),
                    promo.getDiscountValue(), BigDecimal.ZERO, invalidReason);
        }

        BigDecimal base = subtotal == null ? BigDecimal.ZERO : subtotal.max(BigDecimal.ZERO);
        BigDecimal discount = computeDiscount(promo, base);
        return new PromoValidationResponse(true, promo.getCode(), promo.getDiscountType(),
                promo.getDiscountValue(), discount, "Promo code applied");
    }

    @Transactional
    public AppliedPromo applyPromoForUpdate(UUID eventId, String rawCode, BigDecimal subtotal, Instant now) {
        String code = rawCode.trim().toUpperCase(Locale.ROOT);
        PromoCode promo = promoCodeRepository.findByEventIdAndCodeForUpdate(eventId, code)
                .orElseThrow(() -> new BadRequestException("Invalid promo code '" + code + "'"));

        String error = checkUsability(promo, now);
        if (error != null) {
            throw new ConflictException(error);
        }

        BigDecimal discount = computeDiscount(promo, subtotal);
        promo.setUsedCount(promo.getUsedCount() + 1);
        promoCodeRepository.save(promo);
        return new AppliedPromo(promo.getCode(), discount);
    }

    private String checkUsability(PromoCode promo, Instant now) {
        if (!promo.isActive()) {
            return "Promo code is inactive";
        }
        if (promo.getValidUntil() != null && now.isAfter(promo.getValidUntil())) {
            return "Promo code has expired";
        }
        if (promo.getUsedCount() >= promo.getMaxUses()) {
            return "Promo code usage limit reached";
        }
        return null;
    }

    private BigDecimal computeDiscount(PromoCode promo, BigDecimal subtotal) {
        if (subtotal.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        }
        BigDecimal rawDiscount;
        if (promo.getDiscountType() == PromoDiscountType.PERCENTAGE) {
            rawDiscount = subtotal.multiply(promo.getDiscountValue())
                    .divide(HUNDRED, 4, RoundingMode.HALF_UP);
        } else {
            rawDiscount = promo.getDiscountValue().setScale(4, RoundingMode.HALF_UP);
        }
        return rawDiscount.min(subtotal).setScale(4, RoundingMode.HALF_UP);
    }

    private PromoCodeResponse toResponse(PromoCode promo) {
        return new PromoCodeResponse(
                promo.getId(),
                promo.getEvent().getId(),
                promo.getCode(),
                promo.getDiscountType(),
                promo.getDiscountValue(),
                promo.getMaxUses(),
                promo.getUsedCount(),
                promo.getValidUntil(),
                promo.isActive(),
                promo.getCreatedAt()
        );
    }

    public record AppliedPromo(String code, BigDecimal discountAmount) {
    }
}
