package com.eventsphere.eventsphere.payout.controller;

import com.eventsphere.eventsphere.auth.security.SecurityUtils;
import com.eventsphere.eventsphere.common.dto.ApiResponse;
import com.eventsphere.eventsphere.common.dto.PagedResponse;
import com.eventsphere.eventsphere.payout.dto.CreatePayoutRequest;
import com.eventsphere.eventsphere.payout.dto.OrganizerPayoutSummaryResponse;
import com.eventsphere.eventsphere.payout.dto.PayoutRequestResponse;
import com.eventsphere.eventsphere.payout.dto.ReviewPayoutRequest;
import com.eventsphere.eventsphere.payout.entity.PayoutStatus;
import com.eventsphere.eventsphere.payout.service.OrganizerPayoutService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Organizer Payouts", description = "Organizer settlement balance, payout requests, and Super Admin payout disbursements")
public class OrganizerPayoutController {

    private final OrganizerPayoutService payoutService;

    public OrganizerPayoutController(OrganizerPayoutService payoutService) {
        this.payoutService = payoutService;
    }

    @GetMapping("/organizer/payouts")
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "View organizer net balance and payout request history")
    public ResponseEntity<ApiResponse<OrganizerPayoutSummaryResponse>> myPayouts(
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                payoutService.getOrganizerSummary(SecurityUtils.currentUserId(), pageable)
        ));
    }

    @PostMapping("/organizer/payouts")
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "Request a settlement payout across bank, Telebirr, Chapa, SWIFT/IBAN, or Wise")
    public ResponseEntity<ApiResponse<PayoutRequestResponse>> requestPayout(
            @Valid @RequestBody CreatePayoutRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Payout request submitted",
                payoutService.requestPayout(SecurityUtils.currentUserId(), request)
        ));
    }

    @GetMapping("/admin/payouts")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Operation(summary = "List organizer payout requests for Super Admin settlement")
    public ResponseEntity<ApiResponse<PagedResponse<PayoutRequestResponse>>> adminList(
            @RequestParam(required = false) PayoutStatus status,
            @PageableDefault(size = 25) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(payoutService.listAllForAdmin(status, pageable)));
    }

    @PostMapping("/admin/payouts/{payoutId}/review")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Operation(summary = "Approve, mark as paid, or reject an organizer payout request")
    public ResponseEntity<ApiResponse<PayoutRequestResponse>> review(
            @PathVariable UUID payoutId,
            @Valid @RequestBody ReviewPayoutRequest request,
            HttpServletRequest httpRequest
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Payout updated",
                payoutService.reviewPayout(SecurityUtils.currentUserId(), payoutId, request, httpRequest.getRemoteAddr())
        ));
    }
}
