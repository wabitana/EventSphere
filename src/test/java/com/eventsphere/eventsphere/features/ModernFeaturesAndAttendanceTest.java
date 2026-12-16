package com.eventsphere.eventsphere.features;

import com.eventsphere.eventsphere.auth.service.TokenCryptoService;
import com.eventsphere.eventsphere.booking.entity.Booking;
import com.eventsphere.eventsphere.booking.entity.BookingItem;
import com.eventsphere.eventsphere.booking.repository.BookingRepository;
import com.eventsphere.eventsphere.booking.service.BookingService;
import com.eventsphere.eventsphere.checkin.dto.AttendanceSheetResponse;
import com.eventsphere.eventsphere.checkin.repository.CheckinLogRepository;
import com.eventsphere.eventsphere.checkin.repository.EventStaffAssignmentRepository;
import com.eventsphere.eventsphere.checkin.service.CheckinAuditService;
import com.eventsphere.eventsphere.checkin.service.CheckinService;
import com.eventsphere.eventsphere.common.exception.ConflictException;
import com.eventsphere.eventsphere.config.AppProperties;
import com.eventsphere.eventsphere.event.entity.Event;
import com.eventsphere.eventsphere.event.repository.EventAnnouncementRepository;
import com.eventsphere.eventsphere.event.repository.EventFaqRepository;
import com.eventsphere.eventsphere.event.repository.EventRepository;
import com.eventsphere.eventsphere.event.repository.EventSessionRepository;
import com.eventsphere.eventsphere.event.service.EventExtrasService;
import com.eventsphere.eventsphere.event.service.EventService;
import com.eventsphere.eventsphere.notification.service.NotificationService;
import com.eventsphere.eventsphere.promo.dto.PromoValidationResponse;
import com.eventsphere.eventsphere.promo.entity.PromoCode;
import com.eventsphere.eventsphere.promo.entity.PromoDiscountType;
import com.eventsphere.eventsphere.promo.repository.PromoCodeRepository;
import com.eventsphere.eventsphere.promo.service.PromoCodeService;
import com.eventsphere.eventsphere.qr.service.QrCodeImageService;
import com.eventsphere.eventsphere.qr.service.QrCryptoService;
import com.eventsphere.eventsphere.ticket.dto.TicketTransferResponse;
import com.eventsphere.eventsphere.ticket.entity.IssuedTicket;
import com.eventsphere.eventsphere.ticket.entity.IssuedTicketStatus;
import com.eventsphere.eventsphere.ticket.entity.TicketType;
import com.eventsphere.eventsphere.ticket.mapper.IssuedTicketMapper;
import com.eventsphere.eventsphere.ticket.repository.IssuedTicketRepository;
import com.eventsphere.eventsphere.ticket.repository.TicketTransferRepository;
import com.eventsphere.eventsphere.ticket.repository.TicketTypeRepository;
import com.eventsphere.eventsphere.ticket.service.IssuedTicketService;
import com.eventsphere.eventsphere.user.entity.User;
import com.eventsphere.eventsphere.user.entity.UserRole;
import com.eventsphere.eventsphere.user.entity.UserStatus;
import com.eventsphere.eventsphere.user.repository.UserRepository;
import com.eventsphere.eventsphere.venue.entity.Venue;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ModernFeaturesAndAttendanceTest {

    @Mock private IssuedTicketRepository issuedTicketRepository;
    @Mock private EventStaffAssignmentRepository staffAssignmentRepository;
    @Mock private CheckinLogRepository checkinLogRepository;
    @Mock private UserRepository userRepository;
    @Mock private EventService eventService;
    @Mock private QrCryptoService qrCryptoService;
    @Mock private CheckinAuditService auditService;
    @Mock private SimpMessagingTemplate messagingTemplate;
    @Mock private PromoCodeRepository promoCodeRepository;
    @Mock private BookingService bookingService;
    @Mock private QrCodeImageService qrCodeImageService;
    @Mock private IssuedTicketMapper issuedTicketMapper;
    @Mock private ApplicationEventPublisher eventPublisher;
    @Mock private TicketTransferRepository ticketTransferRepository;
    @Mock private NotificationService notificationService;
    @Mock private EventRepository eventRepository;
    @Mock private EventSessionRepository sessionRepository;
    @Mock private EventFaqRepository faqRepository;
    @Mock private EventAnnouncementRepository announcementRepository;
    @Mock private TicketTypeRepository ticketTypeRepository;
    @Mock private BookingRepository bookingRepository;

    @Test
    void organizerAttendanceSheetAndCsvExportSummarizeTierProgress() {
        CheckinService checkinService = new CheckinService(
                issuedTicketRepository, staffAssignmentRepository, checkinLogRepository,
                userRepository, eventService, qrCryptoService, auditService, messagingTemplate
        );

        UUID organizerId = UUID.randomUUID();
        UUID eventId = UUID.randomUUID();
        User organizer = new User();
        organizer.setId(organizerId);
        organizer.setFullName("Org Owner");

        Event event = new Event();
        event.setId(eventId);
        event.setTitle("Addis Tech Summit");
        event.setSlug("addis-tech-summit");
        event.setTimezone("Africa/Addis_Ababa");
        event.setOrganizer(organizer);

        TicketType vip = new TicketType();
        vip.setName("VIP");

        User att1 = new User();
        att1.setFullName("Abebe Kebede");
        att1.setEmail("abebe@example.com");

        User att2 = new User();
        att2.setFullName("Sara Tesfaye");
        att2.setEmail("sara@example.com");

        IssuedTicket t1 = new IssuedTicket();
        t1.setId(UUID.randomUUID());
        t1.setTicketSerial("ES-TKT-AAA111");
        t1.setTicketType(vip);
        t1.setAttendee(att1);
        t1.setStatus(IssuedTicketStatus.USED);
        t1.setIssuedAt(Instant.now().minus(2, ChronoUnit.HOURS));
        t1.setCheckedInAt(Instant.now().minus(10, ChronoUnit.MINUTES));
        t1.setCheckedInBy(organizer);

        IssuedTicket t2 = new IssuedTicket();
        t2.setId(UUID.randomUUID());
        t2.setTicketSerial("ES-TKT-BBB222");
        t2.setTicketType(vip);
        t2.setAttendee(att2);
        t2.setStatus(IssuedTicketStatus.VALID);
        t2.setIssuedAt(Instant.now().minus(1, ChronoUnit.HOURS));

        when(eventService.loadEvent(eventId)).thenReturn(event);
        when(issuedTicketRepository.findByEventIdOrderByIssuedAtAsc(eventId)).thenReturn(List.of(t1, t2));
        when(issuedTicketRepository.countByEventId(eventId)).thenReturn(2L);
        when(issuedTicketRepository.countByEventIdAndStatus(eventId, IssuedTicketStatus.USED)).thenReturn(1L);
        when(issuedTicketRepository.countByEventIdAndStatus(eventId, IssuedTicketStatus.VALID)).thenReturn(1L);

        AttendanceSheetResponse sheet = checkinService.getAttendanceSheet(organizerId, UserRole.ORGANIZER, eventId);
        assertEquals(2, sheet.records().size());
        assertEquals(1, sheet.tierBreakdown().size());
        assertEquals(50.0, sheet.tierBreakdown().get(0).attendanceRatePercent());

        CheckinService.AttendanceCsvExport csv = checkinService.exportAttendanceCsv(organizerId, UserRole.ORGANIZER, eventId);
        assertEquals("addis-tech-summit", csv.eventSlug());
        assertTrue(csv.csvContent().contains("ES-TKT-AAA111"));
        assertTrue(csv.csvContent().contains("Abebe Kebede"));
        assertTrue(csv.csvContent().contains("Org Owner"));
    }

    @Test
    void promoCodeValidationAndAtomicUsageCap() {
        PromoCodeService promoService = new PromoCodeService(promoCodeRepository, eventService);
        UUID eventId = UUID.randomUUID();

        PromoCode promo = new PromoCode();
        promo.setCode("SAVE20");
        promo.setDiscountType(PromoDiscountType.PERCENTAGE);
        promo.setDiscountValue(new BigDecimal("20.0000"));
        promo.setMaxUses(2);
        promo.setUsedCount(1);
        promo.setActive(true);
        promo.setValidUntil(Instant.now().plus(1, ChronoUnit.DAYS));

        when(promoCodeRepository.findByEventIdAndCodeIgnoreCase(eventId, "SAVE20")).thenReturn(Optional.of(promo));
        PromoValidationResponse validation = promoService.validatePromo(eventId, "save20", new BigDecimal("500.00"));
        assertTrue(validation.valid());
        assertEquals(0, new BigDecimal("100.0000").compareTo(validation.estimatedDiscount()));

        when(promoCodeRepository.findByEventIdAndCodeForUpdate(eventId, "SAVE20")).thenReturn(Optional.of(promo));
        when(promoCodeRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        PromoCodeService.AppliedPromo applied = promoService.applyPromoForUpdate(eventId, "save20", new BigDecimal("500.00"), Instant.now());
        assertEquals("SAVE20", applied.code());
        assertEquals(2, promo.getUsedCount());

        assertThrows(ConflictException.class,
                () -> promoService.applyPromoForUpdate(eventId, "SAVE20", new BigDecimal("500.00"), Instant.now()));
    }

    @Test
    void ticketTransferRotatesQrPayloadAndNotifiesRecipient() {
        AppProperties appProperties = new AppProperties();
        appProperties.getSecurity().getJwt().setSecret(
                Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8))
        );
        QrCryptoService realQr = new QrCryptoService(new TokenCryptoService(), appProperties, "");

        IssuedTicketService ticketService = new IssuedTicketService(
                issuedTicketRepository, bookingService, eventService, realQr,
                qrCodeImageService, issuedTicketMapper, eventPublisher,
                userRepository, ticketTransferRepository, notificationService
        );

        UUID ownerId = UUID.randomUUID();
        UUID recipientId = UUID.randomUUID();
        UUID ticketId = UUID.randomUUID();

        User owner = new User();
        owner.setId(ownerId);
        owner.setFullName("Sender User");
        owner.setEmail("sender@example.com");
        owner.setStatus(UserStatus.ACTIVE);

        User recipient = new User();
        recipient.setId(recipientId);
        recipient.setFullName("Recipient User");
        recipient.setEmail("friend@example.com");
        recipient.setStatus(UserStatus.ACTIVE);

        Event event = new Event();
        event.setId(UUID.randomUUID());
        event.setTitle("Live Concert");
        event.setEndAt(Instant.now().plus(3, ChronoUnit.DAYS));

        String oldPayload = realQr.createSignedPayload("ES-TKT-OLD111");
        String oldHash = realQr.hashPayload(oldPayload);

        IssuedTicket ticket = new IssuedTicket();
        ticket.setId(ticketId);
        ticket.setAttendee(owner);
        ticket.setEvent(event);
        ticket.setBooking(new Booking());
        ticket.setBookingItem(new BookingItem());
        ticket.setTicketType(new TicketType());
        ticket.setTicketSerial("ES-TKT-OLD111");
        ticket.setQrPayload(oldPayload);
        ticket.setQrTokenHash(oldHash);
        ticket.setStatus(IssuedTicketStatus.VALID);

        when(issuedTicketRepository.findById(ticketId)).thenReturn(Optional.of(ticket));
        when(userRepository.findByEmailIgnoreCase("friend@example.com")).thenReturn(Optional.of(recipient));
        when(issuedTicketRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        TicketTransferResponse result = ticketService.transferTicket(ownerId, ticketId, "friend@example.com");
        assertEquals("ES-TKT-OLD111", result.previousSerial());
        assertNotEquals("ES-TKT-OLD111", result.newSerial());
        assertNotEquals(oldHash, ticket.getQrTokenHash());
        assertEquals(recipientId, ticket.getAttendee().getId());
        verify(ticketTransferRepository).save(any());
    }

    @Test
    void calendarIcsExportGeneratesValidVCalendar() {
        EventExtrasService extrasService = new EventExtrasService(
                eventService, eventRepository, sessionRepository, faqRepository,
                announcementRepository, ticketTypeRepository, bookingRepository,
                userRepository, notificationService
        );

        UUID eventId = UUID.randomUUID();
        Venue venue = new Venue();
        venue.setName("Millennium Hall");
        venue.setCity("Addis Ababa");
        venue.setCountry("Ethiopia");

        Event event = new Event();
        event.setId(eventId);
        event.setTitle("Design Expo");
        event.setSlug("design-expo");
        event.setDescription("Annual expo");
        event.setVenue(venue);
        event.setStartAt(Instant.parse("2026-12-20T09:00:00Z"));
        event.setEndAt(Instant.parse("2026-12-20T17:00:00Z"));

        when(eventService.loadEvent(eventId)).thenReturn(event);
        EventExtrasService.IcsCalendarResult result = extrasService.buildCalendarIcs(eventId);
        assertEquals("design-expo", result.slug());
        assertTrue(result.icsContent().contains("BEGIN:VCALENDAR"));
        assertTrue(result.icsContent().contains("DTSTART:20261220T090000Z"));
        assertTrue(result.icsContent().contains("Millennium Hall"));
    }
}
