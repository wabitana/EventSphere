package com.eventsphere.eventsphere.analytics.service;

import com.eventsphere.eventsphere.analytics.dto.AdminAnalyticsResponse;
import com.eventsphere.eventsphere.analytics.dto.OrganizerAnalyticsResponse;
import com.eventsphere.eventsphere.booking.entity.BookingStatus;
import com.eventsphere.eventsphere.booking.repository.BookingRepository;
import com.eventsphere.eventsphere.common.repository.PlatformSettingRepository;
import com.eventsphere.eventsphere.event.entity.Event;
import com.eventsphere.eventsphere.event.entity.EventStatus;
import com.eventsphere.eventsphere.event.repository.EventRepository;
import com.eventsphere.eventsphere.payment.repository.PaymentRepository;
import com.eventsphere.eventsphere.ticket.entity.IssuedTicketStatus;
import com.eventsphere.eventsphere.ticket.repository.IssuedTicketRepository;
import com.eventsphere.eventsphere.ticket.repository.TicketTypeRepository;
import com.eventsphere.eventsphere.user.entity.UserRole;
import com.eventsphere.eventsphere.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AnalyticsServiceTest {

    @Mock
    private EventRepository eventRepository;
    @Mock
    private BookingRepository bookingRepository;
    @Mock
    private IssuedTicketRepository issuedTicketRepository;
    @Mock
    private TicketTypeRepository ticketTypeRepository;
    @Mock
    private PaymentRepository paymentRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private PlatformSettingRepository platformSettingRepository;

    private AnalyticsService analyticsService;

    @BeforeEach
    void setUp() {
        analyticsService = new AnalyticsService(
                eventRepository,
                bookingRepository,
                issuedTicketRepository,
                ticketTypeRepository,
                paymentRepository,
                userRepository,
                platformSettingRepository
        );
    }

    @Test
    void computesOrganizerGrossFeesRefundsNetAndCheckInRate() {
        UUID organizerId = UUID.randomUUID();
        Event ev = new Event();
        ev.setId(UUID.randomUUID());
        ev.setTitle("Summit");

        when(platformSettingRepository.findBySettingKey("platform.default.currency")).thenReturn(Optional.empty());
        when(eventRepository.countByOrganizerIdAndStatus(organizerId, EventStatus.PUBLISHED)).thenReturn(1L);
        when(eventRepository.countByOrganizerId(organizerId)).thenReturn(2L);
        when(bookingRepository.countByOrganizerIdAndStatus(organizerId, BookingStatus.CONFIRMED)).thenReturn(5L);
        when(issuedTicketRepository.countByOrganizerIdAndStatusIn(organizerId, List.of(IssuedTicketStatus.VALID, IssuedTicketStatus.USED)))
                .thenReturn(10L);
        when(issuedTicketRepository.countByOrganizerIdAndStatusIn(organizerId, List.of(IssuedTicketStatus.USED)))
                .thenReturn(7L);
        when(bookingRepository.sumOrganizerFinancialsByStatus(organizerId, BookingStatus.CONFIRMED))
                .thenReturn(new Object[]{new BigDecimal("5000.00"), new BigDecimal("250.00"), new BigDecimal("4750.00")});
        when(bookingRepository.sumOrganizerFinancialsByStatus(organizerId, BookingStatus.REFUNDED))
                .thenReturn(new Object[]{new BigDecimal("500.00"), new BigDecimal("25.00"), new BigDecimal("475.00")});
        when(issuedTicketRepository.countOrganizerTicketStatsByEvent(organizerId)).thenReturn(List.of());
        when(bookingRepository.sumOrganizerEventFinancials(organizerId, BookingStatus.CONFIRMED)).thenReturn(List.of());
        when(eventRepository.findByOrganizerId(organizerId)).thenReturn(List.of(ev));
        when(ticketTypeRepository.findOrganizerTicketTierPerformance(organizerId)).thenReturn(List.of());

        OrganizerAnalyticsResponse res = analyticsService.getOrganizerAnalytics(organizerId);

        assertThat(res.grossSalesAmount()).isEqualByComparingTo("5000.0000");
        assertThat(res.platformFeesAmount()).isEqualByComparingTo("250.0000");
        assertThat(res.refundedAmount()).isEqualByComparingTo("500.0000");
        assertThat(res.netRevenueAmount()).isEqualByComparingTo("4750.0000");
        assertThat(res.checkInRatePercent()).isEqualTo(70.0);
    }

    @Test
    void computesAdminAnalyticsWithNetPlatformVolume() {
        when(platformSettingRepository.findBySettingKey("platform.default.currency")).thenReturn(Optional.empty());
        when(userRepository.count()).thenReturn(100L);
        when(userRepository.countByRole(UserRole.ORGANIZER)).thenReturn(10L);
        when(userRepository.countByRole(UserRole.ATTENDEE)).thenReturn(85L);
        when(eventRepository.count()).thenReturn(20L);
        when(eventRepository.countByStatus(EventStatus.PUBLISHED)).thenReturn(12L);
        when(paymentRepository.sumPlatformPaymentMetrics(any()))
                .thenReturn(new Object[]{40L, new BigDecimal("20000.00"), new BigDecimal("1000.00"), new BigDecimal("1500.00")});
        when(eventRepository.findPopularCategoriesMetrics()).thenReturn(List.of());

        AdminAnalyticsResponse res = analyticsService.getAdminAnalytics();

        assertThat(res.totalUsers()).isEqualTo(100L);
        assertThat(res.grossPlatformVolume()).isEqualByComparingTo("20000.0000");
        assertThat(res.platformFeeRevenue()).isEqualByComparingTo("1000.0000");
        assertThat(res.totalRefunded()).isEqualByComparingTo("1500.0000");
        assertThat(res.netPlatformVolume()).isEqualByComparingTo("18500.0000");
    }
}
