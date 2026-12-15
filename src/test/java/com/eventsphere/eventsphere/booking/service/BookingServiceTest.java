package com.eventsphere.eventsphere.booking.service;

import com.eventsphere.eventsphere.booking.dto.BookingDetailResponse;
import com.eventsphere.eventsphere.booking.dto.BookingLineRequest;
import com.eventsphere.eventsphere.booking.dto.CreateBookingRequest;
import com.eventsphere.eventsphere.booking.entity.Booking;
import com.eventsphere.eventsphere.booking.entity.BookingItem;
import com.eventsphere.eventsphere.booking.entity.BookingStatus;
import com.eventsphere.eventsphere.booking.event.BookingConfirmedEvent;
import com.eventsphere.eventsphere.booking.mapper.BookingMapper;
import com.eventsphere.eventsphere.booking.repository.BookingRepository;
import com.eventsphere.eventsphere.common.entity.PlatformSetting;
import com.eventsphere.eventsphere.common.exception.ConflictException;
import com.eventsphere.eventsphere.common.exception.ForbiddenException;
import com.eventsphere.eventsphere.common.repository.PlatformSettingRepository;
import com.eventsphere.eventsphere.event.entity.Event;
import com.eventsphere.eventsphere.event.entity.EventStatus;
import com.eventsphere.eventsphere.event.service.EventService;
import com.eventsphere.eventsphere.ticket.entity.TicketCategoryType;
import com.eventsphere.eventsphere.ticket.entity.TicketType;
import com.eventsphere.eventsphere.ticket.service.TicketInventoryService;
import com.eventsphere.eventsphere.user.entity.User;
import com.eventsphere.eventsphere.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {

    @Mock
    private BookingRepository bookingRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private PlatformSettingRepository platformSettingRepository;
    @Mock
    private EventService eventService;
    @Mock
    private TicketInventoryService ticketInventoryService;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    private BookingService bookingService;
    private User attendee;
    private User otherUser;
    private Event event;
    private TicketType paidTier;
    private TicketType freeTier;

    @BeforeEach
    void setUp() {
        bookingService = new BookingService(
                bookingRepository,
                userRepository,
                platformSettingRepository,
                eventService,
                ticketInventoryService,
                new BookingMapper(),
                eventPublisher
        );

        attendee = new User();
        attendee.setId(UUID.randomUUID());
        attendee.setEmail("att@test.com");
        attendee.setFullName("Attendee");

        otherUser = new User();
        otherUser.setId(UUID.randomUUID());
        otherUser.setEmail("other@test.com");
        otherUser.setFullName("Other");

        event = new Event();
        event.setId(UUID.randomUUID());
        event.setTitle("Addis Tech Expo");
        event.setSlug("addis-tech-expo");
        event.setStatus(EventStatus.PUBLISHED);
        event.setCurrency("ETB");
        event.setTimezone("Africa/Addis_Ababa");
        event.setStartAt(Instant.now().plus(5, ChronoUnit.DAYS));
        event.setEndAt(Instant.now().plus(6, ChronoUnit.DAYS));
        event.setRegistrationDeadline(Instant.now().plus(4, ChronoUnit.DAYS));

        paidTier = new TicketType();
        paidTier.setId(UUID.randomUUID());
        paidTier.setEvent(event);
        paidTier.setCategoryType(TicketCategoryType.REGULAR);
        paidTier.setName("General");
        paidTier.setPrice(new BigDecimal("1000.0000"));
        paidTier.setCurrency("ETB");

        freeTier = new TicketType();
        freeTier.setId(UUID.randomUUID());
        freeTier.setEvent(event);
        freeTier.setCategoryType(TicketCategoryType.FREE);
        freeTier.setName("Free Community");
        freeTier.setPrice(BigDecimal.ZERO);
        freeTier.setCurrency("ETB");
    }

    @Test
    void freeBookingConfirmsImmediatelyAndPublishesConfirmedEvent() {
        CreateBookingRequest req = new CreateBookingRequest(event.getId(), List.of(new BookingLineRequest(freeTier.getId(), 2)));

        when(userRepository.findById(attendee.getId())).thenReturn(Optional.of(attendee));
        when(eventService.loadEvent(event.getId())).thenReturn(event);
        when(ticketInventoryService.reserveTickets(eq(event.getId()), any(), any())).thenReturn(Map.of(freeTier.getId(), freeTier));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> {
            Booking b = inv.getArgument(0);
            b.setId(UUID.randomUUID());
            return b;
        });

        BookingDetailResponse response = bookingService.createBooking(attendee.getId(), req, null);

        assertThat(response.status()).isEqualTo(BookingStatus.CONFIRMED);
        assertThat(response.grossAmount()).isEqualByComparingTo("0.0000");
        assertThat(response.expiresAt()).isNull();
        verify(eventPublisher).publishEvent(any(BookingConfirmedEvent.class));
    }

    @Test
    void paidBookingCreatesPendingReservationWithFeeBreakdownAndDoesNotConfirmEarly() {
        CreateBookingRequest req = new CreateBookingRequest(event.getId(), List.of(new BookingLineRequest(paidTier.getId(), 2)));

        PlatformSetting feeSetting = new PlatformSetting();
        feeSetting.setSettingValue("500"); // 5%
        PlatformSetting ttlSetting = new PlatformSetting();
        ttlSetting.setSettingValue("15");

        when(bookingRepository.findByAttendeeIdAndIdempotencyKey(attendee.getId(), "idem-1")).thenReturn(Optional.empty());
        when(userRepository.findById(attendee.getId())).thenReturn(Optional.of(attendee));
        when(eventService.loadEvent(event.getId())).thenReturn(event);
        when(ticketInventoryService.reserveTickets(eq(event.getId()), any(), any())).thenReturn(Map.of(paidTier.getId(), paidTier));
        when(platformSettingRepository.findBySettingKey("platform.fee.bps")).thenReturn(Optional.of(feeSetting));
        when(platformSettingRepository.findBySettingKey("booking.reservation.ttl.minutes")).thenReturn(Optional.of(ttlSetting));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> {
            Booking b = inv.getArgument(0);
            b.setId(UUID.randomUUID());
            return b;
        });

        BookingDetailResponse response = bookingService.createBooking(attendee.getId(), req, "idem-1");

        assertThat(response.status()).isEqualTo(BookingStatus.PENDING);
        assertThat(response.grossAmount()).isEqualByComparingTo("2000.0000");
        assertThat(response.platformFeeAmount()).isEqualByComparingTo("100.0000");
        assertThat(response.netAmount()).isEqualByComparingTo("1900.0000");
        assertThat(response.expiresAt()).isAfter(Instant.now());
        verify(eventPublisher, never()).publishEvent(any(BookingConfirmedEvent.class));
    }

    @Test
    void idempotencyKeyReturnsExistingOnMatchAndRejectsMismatchedPayload() {
        Booking existing = new Booking();
        existing.setId(UUID.randomUUID());
        existing.setBookingReference("ES-20261215-ABCD1234");
        existing.setAttendee(attendee);
        existing.setEvent(event);
        existing.setStatus(BookingStatus.PENDING);
        existing.setGrossAmount(new BigDecimal("1000.0000"));
        existing.setPlatformFeeAmount(new BigDecimal("50.0000"));
        existing.setNetAmount(new BigDecimal("950.0000"));
        existing.setCurrency("ETB");
        BookingItem item = new BookingItem();
        item.setTicketType(paidTier);
        item.setQuantity(1);
        item.setUnitPrice(new BigDecimal("1000.0000"));
        item.setSubtotal(new BigDecimal("1000.0000"));
        item.setCurrency("ETB");
        existing.addItem(item);

        when(bookingRepository.findByAttendeeIdAndIdempotencyKey(attendee.getId(), "idem-dup"))
                .thenReturn(Optional.of(existing));

        CreateBookingRequest matching = new CreateBookingRequest(event.getId(), List.of(new BookingLineRequest(paidTier.getId(), 1)));
        BookingDetailResponse replayed = bookingService.createBooking(attendee.getId(), matching, "idem-dup");
        assertThat(replayed.id()).isEqualTo(existing.getId());
        verify(ticketInventoryService, never()).reserveTickets(any(), any(), any());

        CreateBookingRequest mismatched = new CreateBookingRequest(event.getId(), List.of(new BookingLineRequest(paidTier.getId(), 3)));
        assertThatThrownBy(() -> bookingService.createBooking(attendee.getId(), mismatched, "idem-dup"))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void enforcesOwnershipAndRestoresInventoryOnCancelAndExpiration() {
        Booking pending = new Booking();
        pending.setId(UUID.randomUUID());
        pending.setBookingReference("ES-20261215-XYZ98765");
        pending.setAttendee(attendee);
        pending.setEvent(event);
        pending.setStatus(BookingStatus.PENDING);
        pending.setGrossAmount(new BigDecimal("1000.0000"));
        pending.setPlatformFeeAmount(new BigDecimal("50.0000"));
        pending.setNetAmount(new BigDecimal("950.0000"));
        pending.setExpiresAt(Instant.now().minusSeconds(60));
        BookingItem item = new BookingItem();
        item.setTicketType(paidTier);
        item.setQuantity(2);
        item.setUnitPrice(new BigDecimal("500.0000"));
        item.setSubtotal(new BigDecimal("1000.0000"));
        pending.addItem(item);

        when(bookingRepository.findById(pending.getId())).thenReturn(Optional.of(pending));
        assertThatThrownBy(() -> bookingService.getMyBooking(otherUser.getId(), pending.getId()))
                .isInstanceOf(ForbiddenException.class);

        when(bookingRepository.findByIdForUpdate(pending.getId())).thenReturn(Optional.of(pending));
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> inv.getArgument(0));

        boolean expired = bookingService.expireBookingIfPending(pending.getId(), Instant.now());
        assertThat(expired).isTrue();
        assertThat(pending.getStatus()).isEqualTo(BookingStatus.EXPIRED);
        verify(ticketInventoryService).releaseTickets(Map.of(paidTier.getId(), 2));

        // Confirming an already expired booking must be rejected
        assertThatThrownBy(() -> bookingService.confirmPaidBooking(pending.getId()))
                .isInstanceOf(ConflictException.class);
    }
}
