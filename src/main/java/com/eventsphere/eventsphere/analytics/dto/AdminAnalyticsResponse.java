package com.eventsphere.eventsphere.analytics.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record AdminAnalyticsResponse(
        long totalUsers,
        long totalOrganizers,
        long totalAttendees,
        long totalEvents,
        long publishedEvents,
        long totalTransactions,
        BigDecimal grossPlatformVolume,
        BigDecimal platformFeeRevenue,
        BigDecimal totalRefunded,
        BigDecimal netPlatformVolume,
        String currency,
        List<PopularCategoryItem> popularCategories
) {

    public record PopularCategoryItem(
            UUID categoryId,
            String categoryName,
            long eventCount,
            long ticketsSold
    ) {
    }
}
