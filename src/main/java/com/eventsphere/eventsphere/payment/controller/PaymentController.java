package com.eventsphere.eventsphere.payment.controller;

import com.eventsphere.eventsphere.auth.security.SecurityUtils;
import com.eventsphere.eventsphere.auth.security.UserPrincipal;
import com.eventsphere.eventsphere.common.dto.ApiResponse;
import com.eventsphere.eventsphere.common.dto.PagedResponse;
import com.eventsphere.eventsphere.payment.dto.InitializePaymentRequest;
import com.eventsphere.eventsphere.payment.dto.PaymentResponse;
import com.eventsphere.eventsphere.payment.dto.RefundPaymentRequest;
import com.eventsphere.eventsphere.payment.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/payments")
@Tag(name = "Payments", description = "Payment initialization, server-side verification, history, and refunds")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping("/initialize")
    @Operation(summary = "Initialize an idempotent payment session for a pending booking")
    public ResponseEntity<ApiResponse<PaymentResponse>> initializePayment(
            @Valid @RequestBody InitializePaymentRequest request,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey
    ) {
        PaymentResponse created = paymentService.initializePayment(
                SecurityUtils.currentUserId(),
                request,
                idempotencyKey
        );
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Payment initialized", created));
    }

    @PostMapping("/{paymentReference}/verify")
    @Operation(summary = "Verify payment status directly with the configured provider")
    public ResponseEntity<ApiResponse<PaymentResponse>> verifyPayment(@PathVariable String paymentReference) {
        UserPrincipal principal = SecurityUtils.currentPrincipal();
        PaymentResponse verified = paymentService.verifyPayment(
                principal.getId(),
                principal.getRole(),
                paymentReference
        );
        return ResponseEntity.ok(ApiResponse.ok("Payment verified", verified));
    }

    @GetMapping("/me")
    @Operation(summary = "List authenticated user's payments")
    public ResponseEntity<ApiResponse<PagedResponse<PaymentResponse>>> myPayments(
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                paymentService.listMyPayments(SecurityUtils.currentUserId(), pageable)
        ));
    }

    @GetMapping("/booking/{bookingId}")
    @Operation(summary = "List payments associated with a specific booking")
    public ResponseEntity<ApiResponse<List<PaymentResponse>>> bookingPayments(@PathVariable UUID bookingId) {
        UserPrincipal principal = SecurityUtils.currentPrincipal();
        return ResponseEntity.ok(ApiResponse.ok(
                paymentService.listBookingPayments(principal.getId(), principal.getRole(), bookingId)
        ));
    }

    @PostMapping("/{paymentReference}/refund")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'SUPER_ADMIN')")
    @Operation(summary = "Refund a succeeded payment (organizer owner or Super Admin)")
    public ResponseEntity<ApiResponse<PaymentResponse>> refundPayment(
            @PathVariable String paymentReference,
            @Valid @RequestBody RefundPaymentRequest request
    ) {
        UserPrincipal principal = SecurityUtils.currentPrincipal();
        PaymentResponse refunded = paymentService.refundPayment(
                principal.getId(),
                principal.getRole(),
                paymentReference,
                request
        );
        return ResponseEntity.ok(ApiResponse.ok("Refund processed", refunded));
    }
}
