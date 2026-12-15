package com.eventsphere.eventsphere.analytics.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record OrganizerAnalyticsResponse(
        long publishedEventsCount,
        long totalEventsCount,
        long totalBookingsCount,
        long totalTicketsSold,
        long totalCheckedIn,
        double checkInRatePercent,
        BigDecimal grossSalesAmount,
        BigDecimal platformFeesAmount,
        BigDecimal refundedAmount,
        BigDecimal netRevenueAmount,
        String currency,
        List<EventPerformanceItem> eventPerformance,
        List<TicketTypePerformanceItem> ticketTypePerformance
) {

    public record EventPerformanceItem(
            UUID eventId,
            String eventTitle,
            long ticketsSold,
            long checkedIn,
            BigDecimal grossSales,
            BigDecimal netRevenue
    ) {
    }

    public record TicketTypePerformanceItem(
            String ticketTypeName,
            String eventTitle,
            long soldQuantity,
            long totalQuantity,
            BigDecimal grossSales
    ) {
    }
}
