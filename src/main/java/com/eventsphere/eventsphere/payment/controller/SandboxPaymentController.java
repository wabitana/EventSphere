package com.eventsphere.eventsphere.payment.controller;

import com.eventsphere.eventsphere.auth.security.SecurityUtils;
import com.eventsphere.eventsphere.auth.security.UserPrincipal;
import com.eventsphere.eventsphere.common.dto.ApiResponse;
import com.eventsphere.eventsphere.payment.dto.PaymentResponse;
import com.eventsphere.eventsphere.payment.dto.SandboxSettleRequest;
import com.eventsphere.eventsphere.payment.service.SandboxSettlementService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Isolated sandbox checkout simulator active only when {@code app.payment.sandbox.enabled=true}.
 */
@RestController
@RequestMapping("/api/v1/payments/sandbox")
@ConditionalOnProperty(name = "app.payment.sandbox.enabled", havingValue = "true")
@Tag(name = "Sandbox Payments", description = "Development-only sandbox payment settlement")
public class SandboxPaymentController {

    private final SandboxSettlementService settlementService;

    public SandboxPaymentController(SandboxSettlementService settlementService) {
        this.settlementService = settlementService;
    }

    @PostMapping("/settle")
    @Operation(summary = "Simulate sandbox checkout completion and trigger server-side verification")
    public ResponseEntity<ApiResponse<PaymentResponse>> settle(@Valid @RequestBody SandboxSettleRequest request) {
        UserPrincipal principal = SecurityUtils.currentPrincipal();
        PaymentResponse result = settlementService.settle(
                principal.getId(),
                principal.getRole(),
                request.paymentReference(),
                request.succeed()
        );
        return ResponseEntity.ok(ApiResponse.ok("Sandbox payment settled", result));
    }
}
