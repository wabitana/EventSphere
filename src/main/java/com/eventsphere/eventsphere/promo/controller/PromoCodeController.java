package com.eventsphere.eventsphere.promo.controller;

import com.eventsphere.eventsphere.auth.security.SecurityUtils;
import com.eventsphere.eventsphere.auth.security.UserPrincipal;
import com.eventsphere.eventsphere.common.dto.ApiResponse;
import com.eventsphere.eventsphere.promo.dto.CreatePromoCodeRequest;
import com.eventsphere.eventsphere.promo.dto.PromoCodeResponse;
import com.eventsphere.eventsphere.promo.dto.PromoValidationResponse;
import com.eventsphere.eventsphere.promo.service.PromoCodeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Promo Codes", description = "Event discount coupons and server-side validation")
public class PromoCodeController {

    private final PromoCodeService promoCodeService;

    public PromoCodeController(PromoCodeService promoCodeService) {
        this.promoCodeService = promoCodeService;
    }

    @GetMapping("/events/{eventId}/promos/validate")
    @Operation(summary = "Preview promo code validity and discount for an event")
    public ResponseEntity<ApiResponse<PromoValidationResponse>> validate(
            @PathVariable UUID eventId,
            @RequestParam String code,
            @RequestParam(defaultValue = "0") BigDecimal subtotal
    ) {
        return ResponseEntity.ok(ApiResponse.ok(promoCodeService.validatePromo(eventId, code, subtotal)));
    }

    @PostMapping("/organizer/events/{eventId}/promos")
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "Create a promo code for an organizer-owned event")
    public ResponseEntity<ApiResponse<PromoCodeResponse>> create(
            @PathVariable UUID eventId,
            @Valid @RequestBody CreatePromoCodeRequest request
    ) {
        UserPrincipal principal = SecurityUtils.currentPrincipal();
        return ResponseEntity.ok(ApiResponse.ok("Promo code created", promoCodeService.createPromoCode(principal.getId(), eventId, request)));
    }

    @GetMapping("/organizer/events/{eventId}/promos")
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "List promo codes for an organizer-owned event")
    public ResponseEntity<ApiResponse<List<PromoCodeResponse>>> list(@PathVariable UUID eventId) {
        UserPrincipal principal = SecurityUtils.currentPrincipal();
        return ResponseEntity.ok(ApiResponse.ok(promoCodeService.listEventPromos(principal.getId(), eventId)));
    }

    @PatchMapping("/organizer/events/{eventId}/promos/{promoId}/status")
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "Activate or deactivate a promo code")
    public ResponseEntity<ApiResponse<PromoCodeResponse>> setStatus(
            @PathVariable UUID eventId,
            @PathVariable UUID promoId,
            @RequestBody Map<String, Boolean> body
    ) {
        UserPrincipal principal = SecurityUtils.currentPrincipal();
        boolean active = Boolean.TRUE.equals(body.get("active"));
        return ResponseEntity.ok(ApiResponse.ok("Promo status updated", promoCodeService.setPromoActive(principal.getId(), eventId, promoId, active)));
    }
}
