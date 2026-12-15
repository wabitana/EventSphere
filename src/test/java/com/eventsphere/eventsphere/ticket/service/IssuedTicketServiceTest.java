package com.eventsphere.eventsphere.ticket.service;

import com.eventsphere.eventsphere.auth.service.TokenCryptoService;
import com.eventsphere.eventsphere.booking.entity.Booking;
import com.eventsphere.eventsphere.booking.entity.BookingItem;
import com.eventsphere.eventsphere.booking.entity.BookingStatus;
import com.eventsphere.eventsphere.booking.event.BookingRefundedEvent;
import com.eventsphere.eventsphere.booking.service.BookingService;
import com.eventsphere.eventsphere.common.exception.ForbiddenException;
import com.eventsphere.eventsphere.config.AppProperties;
import com.eventsphere.eventsphere.event.entity.Event;
import com.eventsphere.eventsphere.event.service.EventService;
import com.eventsphere.eventsphere.qr.service.QrCodeImageService;
import com.eventsphere.eventsphere.qr.service.QrCryptoService;
import com.eventsphere.eventsphere.ticket.entity.IssuedTicket;
import com.eventsphere.eventsphere.ticket.entity.IssuedTicketStatus;
import com.eventsphere.eventsphere.ticket.entity.TicketType;
import com.eventsphere.eventsphere.ticket.event.TicketsIssuedEvent;
import com.eventsphere.eventsphere.ticket.mapper.IssuedTicketMapper;
import com.eventsphere.eventsphere.ticket.repository.IssuedTicketRepository;
import com.eventsphere.eventsphere.user.entity.User;
import com.eventsphere.eventsphere.venue.entity.Venue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IssuedTicketServiceTest {

    @Mock
    private IssuedTicketRepository issuedTicketRepository;
    @Mock
    private BookingService bookingService;
    @Mock
    private EventService eventService;
    @Mock
    private ApplicationEventPublisher eventPublisher;

    private IssuedTicketService issuedTicketService;
    private User attendee;
    private User otherUser;
    private Booking confirmedBooking;

    @BeforeEach
    void setUp() {
        AppProperties props = new AppProperties();
        props.getSecurity().getJwt().setSecret(
                Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes())
        );
        QrCryptoService qrCryptoService = new QrCryptoService(new TokenCryptoService(), props, "");

        issuedTicketService = new IssuedTicketService(
                issuedTicketRepository,
                bookingService,
                eventService,
                qrCryptoService,
                new QrCodeImageService(),
                new IssuedTicketMapper(),
                eventPublisher
        );

        attendee = new User();
        attendee.setId(UUID.randomUUID());
        attendee.setFullName("Attendee");

        otherUser = new User();
        otherUser.setId(UUID.randomUUID());

        Venue venue = new Venue();
        venue.setName("Hall");
        venue.setCity("Addis Ababa");

        Event event = new Event();
        event.setId(UUID.randomUUID());
        event.setTitle("Summit");
        event.setVenue(venue);
        event.setStartAt(Instant.now().plusSeconds(3600));
        event.setTimezone("Africa/Addis_Ababa");

        TicketType tier = new TicketType();
        tier.setId(UUID.randomUUID());
        tier.setName("VIP");

        confirmedBooking = new Booking();
        confirmedBooking.setId(UUID.randomUUID());
        confirmedBooking.setBookingReference("ES-1");
        confirmedBooking.setAttendee(attendee);
        confirmedBooking.setEvent(event);
        confirmedBooking.setStatus(BookingStatus.CONFIRMED);

        BookingItem item = new BookingItem();
        item.setId(UUID.randomUUID());
        item.setTicketType(tier);
        item.setQuantity(3);
        confirmedBooking.addItem(item);
    }

    @Test
    void issuesOneUniqueQrTicketPerUnitAndPublishesEvent() {
        when(issuedTicketRepository.findByBookingId(confirmedBooking.getId())).thenReturn(List.of());
        when(bookingService.loadBooking(confirmedBooking.getId())).thenReturn(confirmedBooking);
        when(issuedTicketRepository.saveAll(anyList())).thenAnswer(inv -> inv.getArgument(0));

        List<IssuedTicket> issued = issuedTicketService.issueTicketsForBooking(confirmedBooking.getId());

        assertThat(issued).hasSize(3);
        assertThat(issued).extracting(IssuedTicket::getTicketSerial).doesNotHaveDuplicates();
        assertThat(issued).extracting(IssuedTicket::getQrPayload).doesNotHaveDuplicates();
        assertThat(issued).allMatch(t -> t.getStatus() == IssuedTicketStatus.VALID);
        verify(eventPublisher).publishEvent(any(TicketsIssuedEvent.class));
    }

    @Test
    void blocksAccessToAnotherAttendeesTicketAndMarksRefundedTickets() {
        IssuedTicket ticket = new IssuedTicket();
        ticket.setId(UUID.randomUUID());
        ticket.setAttendee(attendee);
        ticket.setStatus(IssuedTicketStatus.VALID);

        when(issuedTicketRepository.findById(ticket.getId())).thenReturn(Optional.of(ticket));
        assertThatThrownBy(() -> issuedTicketService.getMyTicket(otherUser.getId(), ticket.getId()))
                .isInstanceOf(ForbiddenException.class);

        when(issuedTicketRepository.findByBookingId(confirmedBooking.getId())).thenReturn(List.of(ticket));
        issuedTicketService.onBookingRefunded(new BookingRefundedEvent(confirmedBooking.getId(), UUID.randomUUID(), attendee.getId()));
        assertThat(ticket.getStatus()).isEqualTo(IssuedTicketStatus.REFUNDED);
    }
}
