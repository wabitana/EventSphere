package com.eventsphere.eventsphere.payment.service;

import com.eventsphere.eventsphere.booking.entity.Booking;
import com.eventsphere.eventsphere.booking.entity.BookingStatus;
import com.eventsphere.eventsphere.booking.service.BookingService;
import com.eventsphere.eventsphere.common.exception.BadRequestException;
import com.eventsphere.eventsphere.common.exception.ConflictException;
import com.eventsphere.eventsphere.common.exception.ForbiddenException;
import com.eventsphere.eventsphere.common.exception.UnauthorizedException;
import com.eventsphere.eventsphere.config.AppProperties;
import com.eventsphere.eventsphere.event.entity.Event;
import com.eventsphere.eventsphere.payment.dto.InitializePaymentRequest;
import com.eventsphere.eventsphere.payment.dto.PaymentResponse;
import com.eventsphere.eventsphere.payment.dto.RefundPaymentRequest;
import com.eventsphere.eventsphere.payment.entity.Payment;
import com.eventsphere.eventsphere.payment.entity.PaymentProviderType;
import com.eventsphere.eventsphere.payment.entity.PaymentStatus;
import com.eventsphere.eventsphere.payment.entity.PaymentWebhookEvent;
import com.eventsphere.eventsphere.payment.mapper.PaymentMapper;
import com.eventsphere.eventsphere.payment.provider.HmacSignatureVerifier;
import com.eventsphere.eventsphere.payment.provider.PaymentProviderRegistry;
import com.eventsphere.eventsphere.payment.provider.SandboxPaymentProvider;
import com.eventsphere.eventsphere.payment.repository.PaymentRepository;
import com.eventsphere.eventsphere.payment.repository.PaymentTransactionRepository;
import com.eventsphere.eventsphere.payment.repository.PaymentWebhookEventRepository;
import com.eventsphere.eventsphere.user.entity.User;
import com.eventsphere.eventsphere.user.entity.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock
    private PaymentRepository paymentRepository;
    @Mock
    private PaymentTransactionRepository transactionRepository;
    @Mock
    private PaymentWebhookEventRepository webhookEventRepository;
    @Mock
    private BookingService bookingService;

    private SandboxPaymentProvider sandboxProvider;
    private PaymentService paymentService;
    private AppProperties props;

    private User attendee;
    private User organizer;
    private User otherOrganizer;
    private Booking pendingBooking;

    @BeforeEach
    void setUp() {
        props = new AppProperties();
        props.getPayment().getSandbox().setEnabled(true);
        props.getPayment().getSandbox().setWebhookSecret("test-sandbox-webhook-secret-32-bytes");

        sandboxProvider = new SandboxPaymentProvider(props, JsonMapper.builder().build());
        PaymentProviderRegistry registry = new PaymentProviderRegistry(List.of(sandboxProvider));

        paymentService = new PaymentService(
                paymentRepository,
                transactionRepository,
                webhookEventRepository,
                bookingService,
                registry,
                new PaymentMapper(),
                props
        );

        attendee = new User();
        attendee.setId(UUID.randomUUID());
        attendee.setEmail("buyer@test.com");
        attendee.setFullName("Buyer");

        organizer = new User();
        organizer.setId(UUID.randomUUID());

        otherOrganizer = new User();
        otherOrganizer.setId(UUID.randomUUID());

        Event event = new Event();
        event.setId(UUID.randomUUID());
        event.setOrganizer(organizer);

        pendingBooking = new Booking();
        pendingBooking.setId(UUID.randomUUID());
        pendingBooking.setBookingReference("ES-20261215-BOOK01");
        pendingBooking.setAttendee(attendee);
        pendingBooking.setEvent(event);
        pendingBooking.setStatus(BookingStatus.PENDING);
        pendingBooking.setGrossAmount(new BigDecimal("1000.0000"));
        pendingBooking.setPlatformFeeAmount(new BigDecimal("50.0000"));
        pendingBooking.setNetAmount(new BigDecimal("950.0000"));
        pendingBooking.setCurrency("ETB");
        pendingBooking.setExpiresAt(Instant.now().plusSeconds(900));
    }

    @Test
    void initializesPaymentAndHandlesIdempotency() {
        InitializePaymentRequest req = new InitializePaymentRequest(pendingBooking.getId(), PaymentProviderType.SANDBOX, null);

        when(paymentRepository.findByUserIdAndIdempotencyKey(attendee.getId(), "pay-idem-1")).thenReturn(Optional.empty());
        when(bookingService.loadBooking(pendingBooking.getId())).thenReturn(pendingBooking);
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> {
            Payment p = inv.getArgument(0);
            if (p.getId() == null) {
                p.setId(UUID.randomUUID());
            }
            return p;
        });

        PaymentResponse created = paymentService.initializePayment(attendee.getId(), req, "pay-idem-1");
        assertThat(created.status()).isEqualTo(PaymentStatus.PENDING);
        assertThat(created.checkoutUrl()).contains("/checkout/sandbox");
        assertThat(created.paymentReference()).startsWith("PAY-");

        Payment savedEntity = new Payment();
        savedEntity.setId(created.id());
        savedEntity.setBooking(pendingBooking);
        savedEntity.setUser(attendee);
        savedEntity.setProvider(PaymentProviderType.SANDBOX);
        savedEntity.setPaymentReference(created.paymentReference());
        savedEntity.setAmount(pendingBooking.getGrossAmount());
        savedEntity.setCurrency("ETB");
        savedEntity.setStatus(PaymentStatus.PENDING);

        when(paymentRepository.findByUserIdAndIdempotencyKey(attendee.getId(), "pay-idem-1")).thenReturn(Optional.of(savedEntity));
        PaymentResponse replayed = paymentService.initializePayment(attendee.getId(), req, "pay-idem-1");
        assertThat(replayed.paymentReference()).isEqualTo(created.paymentReference());

        InitializePaymentRequest mismatched = new InitializePaymentRequest(UUID.randomUUID(), PaymentProviderType.SANDBOX, null);
        assertThatThrownBy(() -> paymentService.initializePayment(attendee.getId(), mismatched, "pay-idem-1"))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void rejectsInvalidWebhookSignatureAndDeduplicatesReplayAttacks() {
        String paymentRef = "PAY-TESTWEBHOOK1";
        Payment payment = new Payment();
        payment.setId(UUID.randomUUID());
        payment.setBooking(pendingBooking);
        payment.setUser(attendee);
        payment.setProvider(PaymentProviderType.SANDBOX);
        payment.setPaymentReference(paymentRef);
        payment.setProviderReference("SBX-REF1");
        payment.setAmount(new BigDecimal("1000.0000"));
        payment.setCurrency("ETB");
        payment.setStatus(PaymentStatus.PENDING);

        String rawBody = """
                {
                  "eventId": "evt-1001",
                  "paymentReference": "%s",
                  "providerReference": "SBX-REF1",
                  "status": "SUCCEEDED",
                  "amount": 1000.0000,
                  "currency": "ETB"
                }
                """.formatted(paymentRef);

        assertThatThrownBy(() -> paymentService.handleWebhook(
                PaymentProviderType.SANDBOX,
                Map.of("X-Sandbox-Signature", "forged-sig"),
                rawBody
        )).isInstanceOf(UnauthorizedException.class);

        String validSig = HmacSignatureVerifier.signHex(props.getPayment().getSandbox().getWebhookSecret(), rawBody);

        when(webhookEventRepository.findByProviderAndProviderEventId(PaymentProviderType.SANDBOX, "evt-1001"))
                .thenReturn(Optional.empty());
        when(webhookEventRepository.save(any(PaymentWebhookEvent.class))).thenAnswer(inv -> inv.getArgument(0));
        when(paymentRepository.findByPaymentReferenceForUpdate(paymentRef)).thenReturn(Optional.of(payment));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

        paymentService.handleWebhook(PaymentProviderType.SANDBOX, Map.of("X-Sandbox-Signature", validSig), rawBody);
        assertThat(payment.getStatus()).isEqualTo(PaymentStatus.SUCCEEDED);
        verify(bookingService, times(1)).confirmPaidBooking(pendingBooking.getId());

        // Duplicate callback replay must be ignored cleanly without re-confirming
        PaymentWebhookEvent processedEvent = new PaymentWebhookEvent();
        processedEvent.setProvider(PaymentProviderType.SANDBOX);
        processedEvent.setProviderEventId("evt-1001");
        processedEvent.setProcessed(true);
        when(webhookEventRepository.findByProviderAndProviderEventId(PaymentProviderType.SANDBOX, "evt-1001"))
                .thenReturn(Optional.of(processedEvent));

        paymentService.handleWebhook(PaymentProviderType.SANDBOX, Map.of("X-Sandbox-Signature", validSig), rawBody);
        verify(bookingService, times(1)).confirmPaidBooking(pendingBooking.getId());
    }

    @Test
    void verifiesAmountMismatchAndProcessesPartialThenFullRefundWithOwnershipCheck() {
        String paymentRef = "PAY-REFUND000001";
        Payment payment = new Payment();
        payment.setId(UUID.randomUUID());
        payment.setBooking(pendingBooking);
        payment.setUser(attendee);
        payment.setProvider(PaymentProviderType.SANDBOX);
        payment.setPaymentReference(paymentRef);
        payment.setProviderReference("SBX-REFUND1");
        payment.setAmount(new BigDecimal("1000.0000"));
        payment.setRefundedAmount(BigDecimal.ZERO.setScale(4));
        payment.setCurrency("ETB");
        payment.setStatus(PaymentStatus.PENDING);

        // Underpaid amount returned by provider must be rejected
        sandboxProvider.recordOutcome(paymentRef, "SBX-REFUND1", PaymentStatus.SUCCEEDED, new BigDecimal("500.0000"), "ETB");
        when(paymentRepository.findByPaymentReferenceForUpdate(paymentRef)).thenReturn(Optional.of(payment));
        when(paymentRepository.save(any(Payment.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThatThrownBy(() -> paymentService.verifyPayment(attendee.getId(), UserRole.ATTENDEE, paymentRef))
                .isInstanceOf(ConflictException.class);
        verify(bookingService, never()).confirmPaidBooking(any());

        // Now mark payment SUCCEEDED and test refund RBAC + partial + full refund
        payment.setStatus(PaymentStatus.SUCCEEDED);
        assertThatThrownBy(() -> paymentService.refundPayment(
                otherOrganizer.getId(), UserRole.ORGANIZER, paymentRef, new RefundPaymentRequest(new BigDecimal("100.00"), "No auth")
        )).isInstanceOf(ForbiddenException.class);

        PaymentResponse partial = paymentService.refundPayment(
                organizer.getId(), UserRole.ORGANIZER, paymentRef, new RefundPaymentRequest(new BigDecimal("400.00"), "Partial")
        );
        assertThat(partial.status()).isEqualTo(PaymentStatus.PARTIALLY_REFUNDED);
        assertThat(partial.refundedAmount()).isEqualByComparingTo("400.0000");

        assertThatThrownBy(() -> paymentService.refundPayment(
                organizer.getId(), UserRole.ORGANIZER, paymentRef, new RefundPaymentRequest(new BigDecimal("700.00"), "Too much")
        )).isInstanceOf(BadRequestException.class);

        PaymentResponse full = paymentService.refundPayment(
                organizer.getId(), UserRole.ORGANIZER, paymentRef, new RefundPaymentRequest(new BigDecimal("600.00"), "Full")
        );
        assertThat(full.status()).isEqualTo(PaymentStatus.REFUNDED);
        verify(bookingService).markBookingRefunded(pendingBooking.getId(), "Full");
    }
}
