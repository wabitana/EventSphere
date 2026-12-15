package com.eventsphere.eventsphere.analytics.service;

import com.eventsphere.eventsphere.analytics.dto.AdminAnalyticsResponse;
import com.eventsphere.eventsphere.analytics.dto.OrganizerAnalyticsResponse;
import com.eventsphere.eventsphere.booking.entity.BookingStatus;
import com.eventsphere.eventsphere.booking.repository.BookingRepository;
import com.eventsphere.eventsphere.common.repository.PlatformSettingRepository;
import com.eventsphere.eventsphere.event.entity.Event;
import com.eventsphere.eventsphere.event.entity.EventStatus;
import com.eventsphere.eventsphere.event.repository.EventRepository;
import com.eventsphere.eventsphere.payment.entity.PaymentStatus;
import com.eventsphere.eventsphere.payment.repository.PaymentRepository;
import com.eventsphere.eventsphere.ticket.entity.IssuedTicketStatus;
import com.eventsphere.eventsphere.ticket.repository.IssuedTicketRepository;
import com.eventsphere.eventsphere.ticket.repository.TicketTypeRepository;
import com.eventsphere.eventsphere.user.entity.UserRole;
import com.eventsphere.eventsphere.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Computes organizer and Super Admin platform metrics directly via database aggregate queries,
 * separating gross ticket sales, platform fees, refunds, and net revenue.
 */
@Service
public class AnalyticsService {

    private final EventRepository eventRepository;
    private final BookingRepository bookingRepository;
    private final IssuedTicketRepository issuedTicketRepository;
    private final TicketTypeRepository ticketTypeRepository;
    private final PaymentRepository paymentRepository;
    private final UserRepository userRepository;
    private final PlatformSettingRepository platformSettingRepository;

    public AnalyticsService(
            EventRepository eventRepository,
            BookingRepository bookingRepository,
            IssuedTicketRepository issuedTicketRepository,
            TicketTypeRepository ticketTypeRepository,
            PaymentRepository paymentRepository,
            UserRepository userRepository,
            PlatformSettingRepository platformSettingRepository
    ) {
        this.eventRepository = eventRepository;
        this.bookingRepository = bookingRepository;
        this.issuedTicketRepository = issuedTicketRepository;
        this.ticketTypeRepository = ticketTypeRepository;
        this.paymentRepository = paymentRepository;
        this.userRepository = userRepository;
        this.platformSettingRepository = platformSettingRepository;
    }

    @Transactional(readOnly = true)
    public OrganizerAnalyticsResponse getOrganizerAnalytics(UUID organizerId) {
        String defaultCurrency = resolveDefaultCurrency();
        long publishedCount = eventRepository.countByOrganizerIdAndStatus(organizerId, EventStatus.PUBLISHED);
        long totalEvents = eventRepository.countByOrganizerId(organizerId);
        long totalConfirmedBookings = bookingRepository.countByOrganizerIdAndStatus(organizerId, BookingStatus.CONFIRMED);

        long totalSold = issuedTicketRepository.countByOrganizerIdAndStatusIn(
                organizerId, List.of(IssuedTicketStatus.VALID, IssuedTicketStatus.USED)
        );
        long totalCheckedIn = issuedTicketRepository.countByOrganizerIdAndStatusIn(
                organizerId, List.of(IssuedTicketStatus.USED)
        );
        double checkInRate = totalSold == 0 ? 0.0 : Math.round((totalCheckedIn * 10000.0) / totalSold) / 100.0;

        Object[] confirmedFinancials = unwrapRow(bookingRepository.sumOrganizerFinancialsByStatus(organizerId, BookingStatus.CONFIRMED));
        BigDecimal grossSales = toMoney(confirmedFinancials != null ? confirmedFinancials[0] : null);
        BigDecimal platformFees = toMoney(confirmedFinancials != null ? confirmedFinancials[1] : null);
        BigDecimal netRevenue = toMoney(confirmedFinancials != null ? confirmedFinancials[2] : null);

        Object[] refundedFinancials = unwrapRow(bookingRepository.sumOrganizerFinancialsByStatus(organizerId, BookingStatus.REFUNDED));
        BigDecimal refundedAmount = toMoney(refundedFinancials != null ? refundedFinancials[0] : null);

        Map<UUID, long[]> ticketStatsByEvent = new HashMap<>();
        for (Object[] row : issuedTicketRepository.countOrganizerTicketStatsByEvent(organizerId)) {
            ticketStatsByEvent.put((UUID) row[0], new long[]{toLong(row[1]), toLong(row[2])});
        }

        Map<UUID, BigDecimal[]> financialsByEvent = new HashMap<>();
        for (Object[] row : bookingRepository.sumOrganizerEventFinancials(organizerId, BookingStatus.CONFIRMED)) {
            financialsByEvent.put((UUID) row[0], new BigDecimal[]{toMoney(row[1]), toMoney(row[2])});
        }

        List<Event> organizerEvents = eventRepository.findByOrganizerId(organizerId);
        List<OrganizerAnalyticsResponse.EventPerformanceItem> eventPerformance = organizerEvents.stream()
                .map(ev -> {
                    long[] counts = ticketStatsByEvent.getOrDefault(ev.getId(), new long[]{0L, 0L});
                    BigDecimal[] money = financialsByEvent.getOrDefault(ev.getId(), new BigDecimal[]{zeroMoney(), zeroMoney()});
                    return new OrganizerAnalyticsResponse.EventPerformanceItem(
                            ev.getId(), ev.getTitle(), counts[0], counts[1], money[0], money[1]
                    );
                })
                .toList();

        List<OrganizerAnalyticsResponse.TicketTypePerformanceItem> ticketPerformance = ticketTypeRepository
                .findOrganizerTicketTierPerformance(organizerId).stream()
                .map(row -> new OrganizerAnalyticsResponse.TicketTypePerformanceItem(
                        (String) row[0],
                        (String) row[1],
                        toLong(row[2]),
                        toLong(row[3]),
                        toMoney(row[4])
                ))
                .toList();

        return new OrganizerAnalyticsResponse(
                publishedCount,
                totalEvents,
                totalConfirmedBookings,
                totalSold,
                totalCheckedIn,
                checkInRate,
                grossSales,
                platformFees,
                refundedAmount,
                netRevenue,
                defaultCurrency,
                eventPerformance,
                ticketPerformance
        );
    }

    @Transactional(readOnly = true)
    public AdminAnalyticsResponse getAdminAnalytics() {
        String defaultCurrency = resolveDefaultCurrency();
        long totalUsers = userRepository.count();
        long totalOrganizers = userRepository.countByRole(UserRole.ORGANIZER);
        long totalAttendees = userRepository.countByRole(UserRole.ATTENDEE);
        long totalEvents = eventRepository.count();
        long publishedEvents = eventRepository.countByStatus(EventStatus.PUBLISHED);

        Object[] paymentAgg = unwrapRow(paymentRepository.sumPlatformPaymentMetrics(List.of(
                PaymentStatus.SUCCEEDED, PaymentStatus.PARTIALLY_REFUNDED, PaymentStatus.REFUNDED
        )));
        long totalTx = toLong(paymentAgg != null ? paymentAgg[0] : 0L);
        BigDecimal grossVolume = toMoney(paymentAgg != null ? paymentAgg[1] : null);
        BigDecimal platformFeeRevenue = toMoney(paymentAgg != null ? paymentAgg[2] : null);
        BigDecimal totalRefunded = toMoney(paymentAgg != null ? paymentAgg[3] : null);
        BigDecimal netVolume = grossVolume.subtract(totalRefunded).setScale(4, RoundingMode.HALF_UP);

        List<AdminAnalyticsResponse.PopularCategoryItem> popularCategories = eventRepository
                .findPopularCategoriesMetrics().stream()
                .map(row -> new AdminAnalyticsResponse.PopularCategoryItem(
                        (UUID) row[0],
                        (String) row[1],
                        toLong(row[2]),
                        toLong(row[3])
                ))
                .toList();

        return new AdminAnalyticsResponse(
                totalUsers,
                totalOrganizers,
                totalAttendees,
                totalEvents,
                publishedEvents,
                totalTx,
                grossVolume,
                platformFeeRevenue,
                totalRefunded,
                netVolume,
                defaultCurrency,
                popularCategories
        );
    }

    private String resolveDefaultCurrency() {
        return platformSettingRepository.findBySettingKey("platform.default.currency")
                .map(s -> s.getSettingValue().trim())
                .orElse("ETB");
    }

    private Object[] unwrapRow(Object[] row) {
        if (row != null && row.length == 1 && row[0] instanceof Object[] nested) {
            return nested;
        }
        return row;
    }

    private BigDecimal zeroMoney() {
        return BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
    }

    private BigDecimal toMoney(Object value) {
        if (value == null) {
            return zeroMoney();
        }
        if (value instanceof BigDecimal bd) {
            return bd.setScale(4, RoundingMode.HALF_UP);
        }
        if (value instanceof Number n) {
            return BigDecimal.valueOf(n.doubleValue()).setScale(4, RoundingMode.HALF_UP);
        }
        return zeroMoney();
    }

    private long toLong(Object value) {
        if (value instanceof Number n) {
            return n.longValue();
        }
        return 0L;
    }
}
