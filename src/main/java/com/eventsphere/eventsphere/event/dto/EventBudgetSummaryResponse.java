package com.eventsphere.eventsphere.event.dto;

import java.math.BigDecimal;
import java.util.List;

public record EventBudgetSummaryResponse(
        BigDecimal netTicketRevenue,
        BigDecimal totalExpenses,
        BigDecimal netProfit,
        String currency,
        List<EventExpenseResponse> expenses
) {
}
