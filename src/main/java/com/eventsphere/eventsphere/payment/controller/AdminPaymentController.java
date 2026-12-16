package com.eventsphere.eventsphere.payment.controller;

import com.eventsphere.eventsphere.common.dto.ApiResponse;
import com.eventsphere.eventsphere.common.dto.PagedResponse;
import com.eventsphere.eventsphere.payment.dto.PaymentResponse;
import com.eventsphere.eventsphere.payment.dto.PaymentTransactionResponse;
import com.eventsphere.eventsphere.payment.entity.PaymentStatus;
import com.eventsphere.eventsphere.payment.service.PaymentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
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

    @GetMapping(value = "/export", produces = "text/csv")
    @Operation(summary = "Export platform transactions ledger as CSV")
    public ResponseEntity<byte[]> exportCsv(@RequestParam(required = false) PaymentStatus status) {
        PagedResponse<PaymentResponse> page = paymentService.listPaymentsForAdmin(
                status,
                PageRequest.of(0, 1000, Sort.by(Sort.Direction.DESC, "createdAt"))
        );
        StringBuilder csv = new StringBuilder();
        csv.append("Payment Reference,Booking Reference,Provider,Status,Amount,Refunded,Currency,Paid At,Created At\n");
        for (PaymentResponse p : page.content()) {
            csv.append(csvEscape(p.paymentReference())).append(',')
                    .append(csvEscape(p.bookingReference())).append(',')
                    .append(csvEscape(p.provider().name())).append(',')
                    .append(csvEscape(p.status().name())).append(',')
                    .append(p.amount()).append(',')
                    .append(p.refundedAmount()).append(',')
                    .append(csvEscape(p.currency())).append(',')
                    .append(csvEscape(p.paidAt() != null ? p.paidAt().toString() : "")).append(',')
                    .append(csvEscape(p.createdAt() != null ? p.createdAt().toString() : ""))
                    .append('\n');
        }
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("eventsphere-transactions.csv").build().toString()
                )
                .body(csv.toString().getBytes(StandardCharsets.UTF_8));
    }

    private String csvEscape(String value) {
        if (value == null) return "\"\"";
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }
}
