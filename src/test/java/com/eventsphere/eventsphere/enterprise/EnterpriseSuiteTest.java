package com.eventsphere.eventsphere.enterprise;

import com.eventsphere.eventsphere.audit.repository.AuditLogRepository;
import com.eventsphere.eventsphere.audit.service.AuditLogService;
import com.eventsphere.eventsphere.booking.entity.BookingStatus;
import com.eventsphere.eventsphere.booking.repository.BookingRepository;
import com.eventsphere.eventsphere.common.exception.BadRequestException;
import com.eventsphere.eventsphere.enterprise.dto.CreateEventPollRequest;
import com.eventsphere.eventsphere.enterprise.dto.EventEnterpriseDetailResponse;
import com.eventsphere.eventsphere.enterprise.dto.EventPollResponse;
import com.eventsphere.eventsphere.enterprise.entity.EventPoll;
import com.eventsphere.eventsphere.enterprise.entity.EventPollOption;
import com.eventsphere.eventsphere.enterprise.entity.EventPollVote;
import com.eventsphere.eventsphere.enterprise.entity.EventResource;
import com.eventsphere.eventsphere.enterprise.repository.EventNetworkingProfileRepository;
import com.eventsphere.eventsphere.enterprise.repository.EventPollOptionRepository;
import com.eventsphere.eventsphere.enterprise.repository.EventPollRepository;
import com.eventsphere.eventsphere.enterprise.repository.EventPollVoteRepository;
import com.eventsphere.eventsphere.enterprise.repository.EventResourceRepository;
import com.eventsphere.eventsphere.enterprise.repository.EventSponsorRepository;
import com.eventsphere.eventsphere.enterprise.service.EventEnterpriseService;
import com.eventsphere.eventsphere.event.entity.Event;
import com.eventsphere.eventsphere.event.repository.EventRepository;
import com.eventsphere.eventsphere.event.service.EventService;
import com.eventsphere.eventsphere.notification.service.NotificationService;
import com.eventsphere.eventsphere.payout.dto.CreatePayoutRequest;
import com.eventsphere.eventsphere.payout.dto.PayoutRequestResponse;
import com.eventsphere.eventsphere.payout.dto.ReviewPayoutRequest;
import com.eventsphere.eventsphere.payout.entity.OrganizerPayoutRequest;
import com.eventsphere.eventsphere.payout.entity.PayoutStatus;
import com.eventsphere.eventsphere.payout.repository.OrganizerPayoutRequestRepository;
import com.eventsphere.eventsphere.payout.service.OrganizerPayoutService;
import com.eventsphere.eventsphere.user.entity.User;
import com.eventsphere.eventsphere.user.entity.UserRole;
import com.eventsphere.eventsphere.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EnterpriseSuiteTest {

    @Mock private OrganizerPayoutRequestRepository payoutRepository;
    @Mock private BookingRepository bookingRepository;
    @Mock private UserRepository userRepository;
    @Mock private NotificationService notificationService;
    @Mock private AuditLogRepository auditLogRepository;

    @Mock private EventService eventService;
    @Mock private EventRepository eventRepository;
    @Mock private EventSponsorRepository sponsorRepository;
    @Mock private EventPollRepository pollRepository;
    @Mock private EventPollOptionRepository pollOptionRepository;
    @Mock private EventPollVoteRepository pollVoteRepository;
    @Mock private EventResourceRepository resourceRepository;
    @Mock private EventNetworkingProfileRepository networkingRepository;

    @Test
    void payoutRequestValidatesBalanceAndAdminReviewLogsAudit() {
        AuditLogService auditLogService = new AuditLogService(auditLogRepository);
        OrganizerPayoutService payoutService = new OrganizerPayoutService(
                payoutRepository, bookingRepository, userRepository, notificationService, auditLogService
        );

        UUID orgId = UUID.randomUUID();
        UUID adminId = UUID.randomUUID();
        User org = new User();
        org.setId(orgId);
        org.setEmail("org@eventsphere.com");
        org.setFullName("Abyssinia Summit");
        org.setRole(UserRole.ORGANIZER);

        User admin = new User();
        admin.setId(adminId);
        admin.setEmail("admin@eventsphere.com");
        admin.setRole(UserRole.SUPER_ADMIN);

        when(userRepository.findById(orgId)).thenReturn(Optional.of(org));
        when(bookingRepository.sumOrganizerFinancialsByStatus(orgId, BookingStatus.CONFIRMED))
                .thenReturn(new Object[]{BigDecimal.valueOf(10000), BigDecimal.valueOf(500), BigDecimal.valueOf(9500)});
        when(payoutRepository.sumAmountByOrganizerAndStatuses(any(), any())).thenReturn(BigDecimal.valueOf(2000));

        assertThrows(BadRequestException.class, () ->
                payoutService.requestPayout(orgId, new CreatePayoutRequest(BigDecimal.valueOf(8000), "TELEBIRR", "0911223344")));

        when(payoutRepository.saveAndFlush(any())).thenAnswer(inv -> {
            OrganizerPayoutRequest p = inv.getArgument(0);
            if (p.getId() == null) p.setId(UUID.randomUUID());
            return p;
        });

        PayoutRequestResponse created = payoutService.requestPayout(
                orgId, new CreatePayoutRequest(BigDecimal.valueOf(3500), "WISE", "IBAN ET8900112233"));
        assertEquals(PayoutStatus.PENDING, created.status());

        OrganizerPayoutRequest stored = new OrganizerPayoutRequest();
        stored.setId(created.id());
        stored.setOrganizer(org);
        stored.setAmount(BigDecimal.valueOf(3500));
        stored.setCurrency("ETB");
        stored.setPayoutMethod("WISE");
        stored.setAccountDetails("IBAN ET8900112233");

        when(userRepository.findById(adminId)).thenReturn(Optional.of(admin));
        when(payoutRepository.findById(created.id())).thenReturn(Optional.of(stored));

        PayoutRequestResponse reviewed = payoutService.reviewPayout(
                adminId, created.id(), new ReviewPayoutRequest(PayoutStatus.PAID, "TX-WISE-99", "Settled"), "127.0.0.1");
        assertEquals(PayoutStatus.PAID, reviewed.status());
        assertEquals("TX-WISE-99", reviewed.referenceCode());
        verify(notificationService).notifyUser(any(), any(), any(), any(), any(), any());
    }

    @Test
    void hybridStreamUrlAndAttendeeResourcesUnlockOnlyForConfirmedTicketHolders() {
        AuditLogService auditLogService = new AuditLogService(auditLogRepository);
        EventEnterpriseService service = new EventEnterpriseService(
                eventService, eventRepository, bookingRepository, userRepository,
                sponsorRepository, pollRepository, pollOptionRepository, pollVoteRepository,
                resourceRepository, networkingRepository, auditLogService
        );

        UUID eventId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();
        UUID attendeeId = UUID.randomUUID();

        User org = new User();
        org.setId(orgId);
        Event ev = new Event();
        ev.setId(eventId);
        ev.setTitle("Global AI Forum");
        ev.setOrganizer(org);
        ev.setEventFormat("HYBRID");
        ev.setStreamPlatform("ZOOM");
        ev.setStreamUrl("https://zoom.us/j/99887766");
        ev.setTags("ai,global,tech");

        EventResource lockedRes = new EventResource();
        lockedRes.setId(UUID.randomUUID());
        lockedRes.setEvent(ev);
        lockedRes.setTitle("Keynote Deck");
        lockedRes.setResourceUrl("https://cdn.example.com/keynote.pdf");
        lockedRes.setAttendeeOnly(true);

        EventResource publicRes = new EventResource();
        publicRes.setId(UUID.randomUUID());
        publicRes.setEvent(ev);
        publicRes.setTitle("Brochure");
        publicRes.setResourceUrl("https://cdn.example.com/brochure.pdf");
        publicRes.setAttendeeOnly(false);

        when(eventService.loadEvent(eventId)).thenReturn(ev);
        when(sponsorRepository.findByEventIdOrderBySortOrderAscCreatedAtAsc(eventId)).thenReturn(List.of());
        when(pollRepository.findByEventIdOrderByCreatedAtDesc(eventId)).thenReturn(List.of());
        when(resourceRepository.findByEventIdOrderByCreatedAtDesc(eventId)).thenReturn(List.of(lockedRes, publicRes));
        when(networkingRepository.findByEventIdAndVisibleTrueOrderByCreatedAtDesc(eventId)).thenReturn(List.of());

        EventEnterpriseDetailResponse guestView = service.getEnterpriseDetails(eventId, null, null);
        assertFalse(guestView.hasStreamAccess());
        assertNull(guestView.streamUrl());
        assertFalse(guestView.resources().get(0).accessible());
        assertNull(guestView.resources().get(0).resourceUrl());
        assertTrue(guestView.resources().get(1).accessible());
        assertNotNull(guestView.resources().get(1).resourceUrl());

        when(bookingRepository.existsByAttendeeIdAndEventIdAndStatus(attendeeId, eventId, BookingStatus.CONFIRMED))
                .thenReturn(true);
        EventEnterpriseDetailResponse ticketedView = service.getEnterpriseDetails(eventId, attendeeId, UserRole.ATTENDEE);
        assertTrue(ticketedView.hasStreamAccess());
        assertEquals("https://zoom.us/j/99887766", ticketedView.streamUrl());
        assertTrue(ticketedView.resources().get(0).accessible());
        assertEquals("https://cdn.example.com/keynote.pdf", ticketedView.resources().get(0).resourceUrl());
    }

    @Test
    void pollCreationAndVoteSwitchingUpdatesCountsCleanly() {
        AuditLogService auditLogService = new AuditLogService(auditLogRepository);
        EventEnterpriseService service = new EventEnterpriseService(
                eventService, eventRepository, bookingRepository, userRepository,
                sponsorRepository, pollRepository, pollOptionRepository, pollVoteRepository,
                resourceRepository, networkingRepository, auditLogService
        );

        UUID eventId = UUID.randomUUID();
        UUID orgId = UUID.randomUUID();
        UUID userId = UUID.randomUUID();
        User org = new User();
        org.setId(orgId);
        User voter = new User();
        voter.setId(userId);
        Event ev = new Event();
        ev.setId(eventId);
        ev.setOrganizer(org);

        UUID pollId = UUID.randomUUID();
        EventPoll poll = new EventPoll();
        poll.setId(pollId);
        poll.setEvent(ev);
        poll.setQuestion("Preferred track?");
        poll.setActive(true);

        EventPollOption opt1 = new EventPollOption();
        opt1.setId(UUID.randomUUID());
        opt1.setPoll(poll);
        opt1.setLabel("AI");
        opt1.setVotesCount(1);

        EventPollOption opt2 = new EventPollOption();
        opt2.setId(UUID.randomUUID());
        opt2.setPoll(poll);
        opt2.setLabel("Cloud");
        opt2.setVotesCount(0);

        when(eventService.loadOwnedEvent(orgId, eventId)).thenReturn(ev);
        when(pollRepository.saveAndFlush(any())).thenReturn(poll);
        when(pollRepository.findByEventIdOrderByCreatedAtDesc(eventId)).thenReturn(List.of(poll));
        when(pollOptionRepository.findByPollIdInOrderBySortOrderAscCreatedAtAsc(any())).thenReturn(List.of(opt1, opt2));

        EventPollResponse created = service.createPoll(orgId, eventId, new CreateEventPollRequest("Preferred track?", List.of("AI", "Cloud")));
        assertEquals("Preferred track?", created.question());

        when(eventService.loadEvent(eventId)).thenReturn(ev);
        when(pollRepository.findByIdAndEventId(pollId, eventId)).thenReturn(Optional.of(poll));
        when(pollOptionRepository.findByIdAndPollId(opt2.getId(), pollId)).thenReturn(Optional.of(opt2));
        when(userRepository.findById(userId)).thenReturn(Optional.of(voter));

        EventPollVote prevVote = new EventPollVote();
        prevVote.setPoll(poll);
        prevVote.setOption(opt1);
        prevVote.setUser(voter);
        when(pollVoteRepository.findByPollIdAndUserId(pollId, userId)).thenReturn(Optional.of(prevVote));

        service.votePoll(userId, eventId, pollId, opt2.getId());
        verify(pollOptionRepository).decrementVote(opt1.getId());
        verify(pollOptionRepository).incrementVote(opt2.getId());
    }
}
