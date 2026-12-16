package com.eventsphere.eventsphere.event.controller;

import com.eventsphere.eventsphere.auth.security.SecurityUtils;
import com.eventsphere.eventsphere.common.dto.ApiResponse;
import com.eventsphere.eventsphere.event.dto.EventBudgetSummaryResponse;
import com.eventsphere.eventsphere.event.dto.EventExpenseRequest;
import com.eventsphere.eventsphere.event.dto.EventExpenseResponse;
import com.eventsphere.eventsphere.event.service.EventExpenseService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/organizer/events/{eventId}/expenses")
@PreAuthorize("hasRole('ORGANIZER')")
@Tag(name = "Organizer Budget", description = "Event expenses, budget breakdown, and net profit calculation")
public class EventExpenseController {

    private final EventExpenseService expenseService;

    public EventExpenseController(EventExpenseService expenseService) {
        this.expenseService = expenseService;
    }

    @GetMapping
    @Operation(summary = "Get budget summary, ticket net revenue, expenses, and net profit")
    public ResponseEntity<ApiResponse<EventBudgetSummaryResponse>> summary(@PathVariable UUID eventId) {
        return ResponseEntity.ok(ApiResponse.ok(
                expenseService.getBudgetSummary(SecurityUtils.currentUserId(), eventId)
        ));
    }

    @PostMapping
    @Operation(summary = "Record an expense item for an event")
    public ResponseEntity<ApiResponse<EventExpenseResponse>> add(
            @PathVariable UUID eventId,
            @Valid @RequestBody EventExpenseRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Expense recorded",
                expenseService.addExpense(SecurityUtils.currentUserId(), eventId, request)
        ));
    }

    @DeleteMapping("/{expenseId}")
    @Operation(summary = "Delete an expense item")
    public ResponseEntity<ApiResponse<Void>> delete(
            @PathVariable UUID eventId,
            @PathVariable UUID expenseId
    ) {
        expenseService.deleteExpense(SecurityUtils.currentUserId(), eventId, expenseId);
        return ResponseEntity.ok(ApiResponse.ok("Expense removed", null));
    }
}
