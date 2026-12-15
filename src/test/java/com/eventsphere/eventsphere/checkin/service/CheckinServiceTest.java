package com.eventsphere.eventsphere.checkin.service;

import com.eventsphere.eventsphere.auth.service.TokenCryptoService;
import com.eventsphere.eventsphere.checkin.dto.CheckinVerifyResponse;
import com.eventsphere.eventsphere.checkin.dto.VerifyCheckinRequest;
import com.eventsphere.eventsphere.checkin.entity.CheckinResult;
import com.eventsphere.eventsphere.checkin.repository.CheckinLogRepository;
import com.eventsphere.eventsphere.checkin.repository.EventStaffAssignmentRepository;
import com.eventsphere.eventsphere.common.exception.BadRequestException;
import com.eventsphere.eventsphere.common.exception.ConflictException;
import com.eventsphere.eventsphere.common.exception.ForbiddenException;
import com.eventsphere.eventsphere.config.AppProperties;
import com.eventsphere.eventsphere.event.entity.Event;
import com.eventsphere.eventsphere.event.service.EventService;
import com.eventsphere.eventsphere.qr.service.QrCryptoService;
import com.eventsphere.eventsphere.ticket.entity.IssuedTicket;
import com.eventsphere.eventsphere.ticket.entity.IssuedTicketStatus;
import com.eventsphere.eventsphere.ticket.entity.TicketType;
import com.eventsphere.eventsphere.ticket.repository.IssuedTicketRepository;
import com.eventsphere.eventsphere.user.entity.User;
import com.eventsphere.eventsphere.user.entity.UserRole;
import com.eventsphere.eventsphere.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.util.Base64;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CheckinServiceTest {

    @Mock
    private IssuedTicketRepository issuedTicketRepository;
    @Mock
    private EventStaffAssignmentRepository staffAssignmentRepository;
    @Mock
    private CheckinLogRepository checkinLogRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private EventService eventService;
    @Mock
    private CheckinAuditService auditService;
    @Mock
    private SimpMessagingTemplate messagingTemplate;

    private QrCryptoService qrCryptoService;
    private CheckinService checkinService;

    private Event event;
    private User staffUser;
    private User attendee;

    @BeforeEach
    void setUp() {
        AppProperties props = new AppProperties();
        props.getSecurity().getJwt().setSecret(
                Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes())
        );
        qrCryptoService = new QrCryptoService(new TokenCryptoService(), props, "");

        checkinService = new CheckinService(
                issuedTicketRepository,
                staffAssignmentRepository,
                checkinLogRepository,
                userRepository,
                eventService,
                qrCryptoService,
                auditService,
                messagingTemplate
        );

        event = new Event();
        event.setId(UUID.randomUUID());

        staffUser = new User();
        staffUser.setId(UUID.randomUUID());
        staffUser.setFullName("Gate Staff");
        staffUser.setRole(UserRole.EVENT_STAFF);

        attendee = new User();
        attendee.setId(UUID.randomUUID());
        attendee.setFullName("Jane Attendee");
    }

    @Test
    void rejectsUnassignedStaffAndManipulatedQrCode() {
        when(eventService.loadEvent(event.getId())).thenReturn(event);
        when(staffAssignmentRepository.existsByEventIdAndStaffUserIdAndActiveTrue(event.getId(), staffUser.getId()))
                .thenReturn(false);

        assertThatThrownBy(() -> checkinService.verifyAndCheckIn(
                staffUser.getId(), UserRole.EVENT_STAFF, new VerifyCheckinRequest(event.getId(), "EST1.fake")
        )).isInstanceOf(ForbiddenException.class);
        verify(auditService).recordAttempt(
                eq(event.getId()), eq(staffUser.getId()), any(), any(), eq(CheckinResult.UNAUTHORIZED), any(), any()
        );

        when(staffAssignmentRepository.existsByEventIdAndStaffUserIdAndActiveTrue(event.getId(), staffUser.getId()))
                .thenReturn(true);
        assertThatThrownBy(() -> checkinService.verifyAndCheckIn(
                staffUser.getId(), UserRole.EVENT_STAFF, new VerifyCheckinRequest(event.getId(), "EST1.fake.sig")
        )).isInstanceOf(BadRequestException.class);
        verify(auditService).recordAttempt(
                eq(event.getId()), eq(staffUser.getId()), any(), any(), eq(CheckinResult.INVALID), any(), any()
        );
    }

    @Test
    void checksInValidTicketOnceAndBlocksDuplicateReuse() {
        String signedQr = qrCryptoService.createSignedPayload("ES-TKT-AAA111");
        String hash = qrCryptoService.hashPayload(signedQr);

        TicketType tier = new TicketType();
        tier.setName("Regular");

        IssuedTicket ticket = new IssuedTicket();
        ticket.setId(UUID.randomUUID());
        ticket.setEvent(event);
        ticket.setTicketType(tier);
        ticket.setAttendee(attendee);
        ticket.setTicketSerial("ES-TKT-AAA111");
        ticket.setQrPayload(signedQr);
        ticket.setQrTokenHash(hash);
        ticket.setStatus(IssuedTicketStatus.VALID);

        when(eventService.loadEvent(event.getId())).thenReturn(event);
        when(staffAssignmentRepository.existsByEventIdAndStaffUserIdAndActiveTrue(event.getId(), staffUser.getId()))
                .thenReturn(true);
        when(issuedTicketRepository.findByQrTokenHashForUpdate(hash)).thenReturn(Optional.of(ticket));
        when(userRepository.findById(staffUser.getId())).thenReturn(Optional.of(staffUser));
        when(issuedTicketRepository.countByEventId(event.getId())).thenReturn(10L);
        when(issuedTicketRepository.countByEventIdAndStatus(event.getId(), IssuedTicketStatus.USED)).thenReturn(1L);
        when(issuedTicketRepository.countByEventIdAndStatus(event.getId(), IssuedTicketStatus.VALID)).thenReturn(9L);

        CheckinVerifyResponse first = checkinService.verifyAndCheckIn(
                staffUser.getId(), UserRole.EVENT_STAFF, new VerifyCheckinRequest(event.getId(), signedQr)
        );
        assertThat(first.valid()).isTrue();
        assertThat(first.result()).isEqualTo(CheckinResult.SUCCESS);
        assertThat(ticket.getStatus()).isEqualTo(IssuedTicketStatus.USED);
        verify(messagingTemplate).convertAndSend(eq("/topic/events/" + event.getId() + "/attendance"), any(Object.class));

        // Second scan must reject with ConflictException and ALREADY_USED log
        assertThatThrownBy(() -> checkinService.verifyAndCheckIn(
                staffUser.getId(), UserRole.EVENT_STAFF, new VerifyCheckinRequest(event.getId(), signedQr)
        )).isInstanceOf(ConflictException.class);
        verify(auditService).recordAttempt(
                eq(event.getId()), eq(staffUser.getId()), eq(ticket.getId()), eq(hash), eq(CheckinResult.ALREADY_USED), any(), any()
        );
    }
}
