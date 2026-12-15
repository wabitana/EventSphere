package com.eventsphere.eventsphere.payment.controller;

import com.eventsphere.eventsphere.common.dto.ApiResponse;
import com.eventsphere.eventsphere.common.dto.PagedResponse;
import com.eventsphere.eventsphere.payment.dto.PaymentResponse;
import com.eventsphere.eventsphere.payment.dto.PaymentTransactionResponse;
import com.eventsphere.eventsphere.payment.entity.PaymentStatus;
import com.eventsphere.eventsphere.payment.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/payments")
@PreAuthorize("hasRole('SUPER_ADMIN')")
@Tag(name = "Admin Payments", description = "Super Admin transaction oversight and payment reconciliation")
public class AdminPaymentController {

    private final PaymentService paymentService;

    public AdminPaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @GetMapping
    @Operation(summary = "List platform payments with optional status filter")
    public ResponseEntity<ApiResponse<PagedResponse<PaymentResponse>>> listPayments(
            @RequestParam(required = false) PaymentStatus status,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(paymentService.listPaymentsForAdmin(status, pageable)));
    }

    @GetMapping("/{paymentReference}/transactions")
    @Operation(summary = "View gateway transaction ledger for a payment")
    public ResponseEntity<ApiResponse<List<PaymentTransactionResponse>>> listTransactions(
            @PathVariable String paymentReference
    ) {
        return ResponseEntity.ok(ApiResponse.ok(paymentService.listPaymentTransactionsForAdmin(paymentReference)));
    }

    @PostMapping("/{paymentReference}/reconcile")
    @Operation(summary = "Reconcile payment status directly with provider")
    public ResponseEntity<ApiResponse<PaymentResponse>> reconcile(@PathVariable String paymentReference) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Payment reconciled",
                paymentService.reconcilePaymentAsAdmin(paymentReference)
        ));
    }
}
