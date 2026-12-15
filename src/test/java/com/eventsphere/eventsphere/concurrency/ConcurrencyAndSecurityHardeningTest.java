package com.eventsphere.eventsphere.concurrency;

import com.eventsphere.eventsphere.auth.service.TokenCryptoService;
import com.eventsphere.eventsphere.booking.entity.Booking;
import com.eventsphere.eventsphere.booking.entity.BookingItem;
import com.eventsphere.eventsphere.checkin.dto.CheckinVerifyResponse;
import com.eventsphere.eventsphere.checkin.dto.VerifyCheckinRequest;
import com.eventsphere.eventsphere.checkin.entity.CheckinResult;
import com.eventsphere.eventsphere.checkin.repository.CheckinLogRepository;
import com.eventsphere.eventsphere.checkin.repository.EventStaffAssignmentRepository;
import com.eventsphere.eventsphere.checkin.service.CheckinAuditService;
import com.eventsphere.eventsphere.checkin.service.CheckinService;
import com.eventsphere.eventsphere.common.exception.ConflictException;
import com.eventsphere.eventsphere.config.AppProperties;
import com.eventsphere.eventsphere.config.ProductionConfigValidator;
import com.eventsphere.eventsphere.event.entity.Event;
import com.eventsphere.eventsphere.event.service.EventService;
import com.eventsphere.eventsphere.qr.service.QrCryptoService;
import com.eventsphere.eventsphere.ticket.entity.IssuedTicket;
import com.eventsphere.eventsphere.ticket.entity.IssuedTicketStatus;
import com.eventsphere.eventsphere.ticket.entity.TicketCategoryType;
import com.eventsphere.eventsphere.ticket.entity.TicketType;
import com.eventsphere.eventsphere.ticket.repository.IssuedTicketRepository;
import com.eventsphere.eventsphere.ticket.repository.TicketTypeRepository;
import com.eventsphere.eventsphere.ticket.service.TicketInventoryService;
import com.eventsphere.eventsphere.user.entity.User;
import com.eventsphere.eventsphere.user.entity.UserRole;
import com.eventsphere.eventsphere.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.concurrent.locks.ReentrantLock;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ConcurrencyAndSecurityHardeningTest {

    @Mock
    private TicketTypeRepository ticketTypeRepository;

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

    @Test
    void concurrentReservationsNeverOversell() throws Exception {
        TicketInventoryService inventoryService = new TicketInventoryService(ticketTypeRepository);

        UUID eventId = UUID.randomUUID();
        UUID tierId = UUID.randomUUID();
        Event event = new Event();
        event.setId(eventId);

        Instant now = Instant.now();
        AtomicInteger persistedAvailable = new AtomicInteger(5);
        ReentrantLock rowLock = new ReentrantLock(true);

        when(ticketTypeRepository.findAllByIdInForUpdate(any())).thenAnswer(invocation -> {
            rowLock.lock();
            @SuppressWarnings("unchecked")
            Collection<UUID> ids = invocation.getArgument(0);
            if (!ids.contains(tierId)) {
                return List.of();
            }
            TicketType snapshot = new TicketType();
            snapshot.setId(tierId);
            snapshot.setEvent(event);
            snapshot.setCategoryType(TicketCategoryType.REGULAR);
            snapshot.setName("General Admission");
            snapshot.setPrice(new BigDecimal("250.0000"));
            snapshot.setCurrency("ETB");
            snapshot.setTotalQuantity(5);
            snapshot.setAvailableQuantity(persistedAvailable.get());
            snapshot.setSaleStartAt(now.minus(1, ChronoUnit.HOURS));
            snapshot.setSaleEndAt(now.plus(1, ChronoUnit.DAYS));
            snapshot.setMaxPerOrder(2);
            snapshot.setActive(true);
            return List.of(snapshot);
        });

        when(ticketTypeRepository.saveAll(any())).thenAnswer(invocation -> {
            @SuppressWarnings("unchecked")
            List<TicketType> saved = invocation.getArgument(0);
            for (TicketType tier : saved) {
                if (tier.getId().equals(tierId)) {
                    persistedAvailable.set(tier.getAvailableQuantity());
                }
            }
            return saved;
        });

        int threads = 16;
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger successCount = new AtomicInteger();
        AtomicInteger conflictCount = new AtomicInteger();

        ExecutorService pool = Executors.newFixedThreadPool(threads);
        List<Future<?>> futures = new ArrayList<>();
        try {
            for (int i = 0; i < threads; i++) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    start.await();
                    try {
                        inventoryService.reserveTickets(eventId, Map.of(tierId, 1), now);
                        successCount.incrementAndGet();
                    } catch (ConflictException ex) {
                        conflictCount.incrementAndGet();
                    } finally {
                        while (rowLock.isHeldByCurrentThread()) {
                            rowLock.unlock();
                        }
                    }
                    return null;
                }));
            }

            ready.await();
            start.countDown();
            for (Future<?> future : futures) {
                future.get();
            }
        } finally {
            pool.shutdownNow();
        }

        assertEquals(5, successCount.get());
        assertEquals(11, conflictCount.get());
        assertEquals(0, persistedAvailable.get());
    }

    @Test
    void concurrentDuplicateQrCheckInAllowsExactlyOneSuccess() throws Exception {
        AppProperties appProperties = new AppProperties();
        appProperties.getSecurity().getJwt().setSecret(
                Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8))
        );
        QrCryptoService qrCryptoService = new QrCryptoService(new TokenCryptoService(), appProperties, "");

        CheckinService checkinService = new CheckinService(
                issuedTicketRepository,
                staffAssignmentRepository,
                checkinLogRepository,
                userRepository,
                eventService,
                qrCryptoService,
                auditService,
                messagingTemplate
        );

        UUID eventId = UUID.randomUUID();
        UUID organizerId = UUID.randomUUID();
        UUID staffId = UUID.randomUUID();
        UUID attendeeId = UUID.randomUUID();

        User organizer = new User();
        organizer.setId(organizerId);
        organizer.setFullName("Organizer User");

        User staffUser = new User();
        staffUser.setId(staffId);
        staffUser.setFullName("Gate Staff");
        staffUser.setRole(UserRole.EVENT_STAFF);

        User attendee = new User();
        attendee.setId(attendeeId);
        attendee.setFullName("Ticket Holder");

        Event event = new Event();
        event.setId(eventId);
        event.setOrganizer(organizer);

        TicketType tier = new TicketType();
        tier.setId(UUID.randomUUID());
        tier.setEvent(event);
        tier.setName("VIP");

        String serial = "EVT-TEST-0001";
        String signedQrPayload = qrCryptoService.createSignedPayload(serial);
        String tokenHash = qrCryptoService.hashPayload(signedQrPayload);

        AtomicReference<IssuedTicketStatus> persistedStatus = new AtomicReference<>(IssuedTicketStatus.VALID);
        AtomicReference<Instant> persistedCheckedInAt = new AtomicReference<>();
        ReentrantLock rowLock = new ReentrantLock(true);

        when(eventService.loadEvent(eventId)).thenReturn(event);
        when(staffAssignmentRepository.existsByEventIdAndStaffUserIdAndActiveTrue(eventId, staffId)).thenReturn(true);
        when(userRepository.findById(staffId)).thenReturn(Optional.of(staffUser));
        when(issuedTicketRepository.countByEventId(eventId)).thenReturn(1L);
        when(issuedTicketRepository.countByEventIdAndStatus(eventId, IssuedTicketStatus.USED)).thenReturn(1L);
        when(issuedTicketRepository.countByEventIdAndStatus(eventId, IssuedTicketStatus.VALID)).thenReturn(0L);

        when(issuedTicketRepository.findByQrTokenHashForUpdate(tokenHash)).thenAnswer(invocation -> {
            rowLock.lock();
            IssuedTicket snapshot = new IssuedTicket();
            snapshot.setId(UUID.randomUUID());
            snapshot.setBooking(new Booking());
            snapshot.setBookingItem(new BookingItem());
            snapshot.setEvent(event);
            snapshot.setTicketType(tier);
            snapshot.setAttendee(attendee);
            snapshot.setTicketSerial(serial);
            snapshot.setQrPayload(signedQrPayload);
            snapshot.setQrTokenHash(tokenHash);
            snapshot.setIssuedAt(Instant.now().minus(1, ChronoUnit.HOURS));
            snapshot.setStatus(persistedStatus.get());
            snapshot.setCheckedInAt(persistedCheckedInAt.get());
            return Optional.of(snapshot);
        });

        when(issuedTicketRepository.save(any(IssuedTicket.class))).thenAnswer(invocation -> {
            IssuedTicket saved = invocation.getArgument(0);
            persistedStatus.set(saved.getStatus());
            persistedCheckedInAt.set(saved.getCheckedInAt());
            return saved;
        });

        int threads = 8;
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger successCount = new AtomicInteger();
        AtomicInteger alreadyUsedCount = new AtomicInteger();

        ExecutorService pool = Executors.newFixedThreadPool(threads);
        List<Future<?>> futures = new ArrayList<>();
        try {
            for (int i = 0; i < threads; i++) {
                futures.add(pool.submit(() -> {
                    ready.countDown();
                    start.await();
                    try {
                        CheckinVerifyResponse response = checkinService.verifyAndCheckIn(
                                staffId,
                                UserRole.EVENT_STAFF,
                                new VerifyCheckinRequest(eventId, signedQrPayload)
                        );
                        assertTrue(response.valid());
                        assertEquals(CheckinResult.SUCCESS, response.result());
                        successCount.incrementAndGet();
                    } catch (ConflictException ex) {
                        alreadyUsedCount.incrementAndGet();
                    } finally {
                        while (rowLock.isHeldByCurrentThread()) {
                            rowLock.unlock();
                        }
                    }
                    return null;
                }));
            }

            ready.await();
            start.countDown();
            for (Future<?> future : futures) {
                future.get();
            }
        } finally {
            pool.shutdownNow();
        }

        assertEquals(1, successCount.get());
        assertEquals(7, alreadyUsedCount.get());
        assertEquals(IssuedTicketStatus.USED, persistedStatus.get());
        verify(auditService, times(1))
                .recordAttempt(eq(eventId), eq(staffId), any(), eq(tokenHash), eq(CheckinResult.SUCCESS), any(), any());
        verify(auditService, times(7))
                .recordAttempt(eq(eventId), eq(staffId), any(), eq(tokenHash), eq(CheckinResult.ALREADY_USED), any(), any());
        verify(messagingTemplate, times(1))
                .convertAndSend(eq("/topic/events/" + eventId + "/attendance"), any(Object.class));
    }

    @Test
    void productionConfigValidatorEnforcesStrongJwtSecretAndDisabledSandbox() {
        AppProperties props = new AppProperties();
        ProductionConfigValidator validator = new ProductionConfigValidator(props);

        // Blank JWT secret rejected
        props.getSecurity().getJwt().setSecret("   ");
        assertThrows(IllegalStateException.class, validator::validate);

        // Non-Base64 JWT secret rejected
        props.getSecurity().getJwt().setSecret("not-valid-base64!!!");
        assertThrows(IllegalStateException.class, validator::validate);

        // Too short (< 32 decoded bytes) rejected
        props.getSecurity().getJwt().setSecret(
                Base64.getEncoder().encodeToString("short-secret".getBytes(StandardCharsets.UTF_8))
        );
        assertThrows(IllegalStateException.class, validator::validate);

        // Strong secret but sandbox enabled rejected in prod
        props.getSecurity().getJwt().setSecret(
                Base64.getEncoder().encodeToString("0123456789abcdef0123456789abcdef".getBytes(StandardCharsets.UTF_8))
        );
        props.getPayment().getSandbox().setEnabled(true);
        assertThrows(IllegalStateException.class, validator::validate);

        // Strong secret and sandbox disabled succeeds
        props.getPayment().getSandbox().setEnabled(false);
        assertDoesNotThrow(validator::validate);
    }
}
