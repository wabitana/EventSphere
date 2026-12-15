package com.eventsphere.eventsphere.payment.service;

import com.eventsphere.eventsphere.booking.entity.Booking;
import com.eventsphere.eventsphere.booking.entity.BookingStatus;
import com.eventsphere.eventsphere.booking.service.BookingService;
import com.eventsphere.eventsphere.common.dto.PagedResponse;
import com.eventsphere.eventsphere.common.exception.BadRequestException;
import com.eventsphere.eventsphere.common.exception.ConflictException;
import com.eventsphere.eventsphere.common.exception.ForbiddenException;
import com.eventsphere.eventsphere.common.exception.ResourceNotFoundException;
import com.eventsphere.eventsphere.common.exception.UnauthorizedException;
import com.eventsphere.eventsphere.config.AppProperties;
import com.eventsphere.eventsphere.payment.dto.InitializePaymentRequest;
import com.eventsphere.eventsphere.payment.dto.PaymentResponse;
import com.eventsphere.eventsphere.payment.dto.PaymentTransactionResponse;
import com.eventsphere.eventsphere.payment.dto.RefundPaymentRequest;
import com.eventsphere.eventsphere.payment.entity.Payment;
import com.eventsphere.eventsphere.payment.entity.PaymentProviderType;
import com.eventsphere.eventsphere.payment.entity.PaymentStatus;
import com.eventsphere.eventsphere.payment.entity.PaymentTransaction;
import com.eventsphere.eventsphere.payment.entity.PaymentTransactionType;
import com.eventsphere.eventsphere.payment.entity.PaymentWebhookEvent;
import com.eventsphere.eventsphere.payment.mapper.PaymentMapper;
import com.eventsphere.eventsphere.payment.provider.PaymentProvider;
import com.eventsphere.eventsphere.payment.provider.PaymentProviderRegistry;
import com.eventsphere.eventsphere.payment.provider.ProviderInitCommand;
import com.eventsphere.eventsphere.payment.provider.ProviderInitResult;
import com.eventsphere.eventsphere.payment.provider.ProviderRefundCommand;
import com.eventsphere.eventsphere.payment.provider.ProviderRefundResult;
import com.eventsphere.eventsphere.payment.provider.ProviderVerifyResult;
import com.eventsphere.eventsphere.payment.provider.ProviderWebhookPayload;
import com.eventsphere.eventsphere.payment.repository.PaymentRepository;
import com.eventsphere.eventsphere.payment.repository.PaymentTransactionRepository;
import com.eventsphere.eventsphere.payment.repository.PaymentWebhookEventRepository;
import com.eventsphere.eventsphere.user.entity.UserRole;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Orchestrates idempotent payment initialization, signed webhook ingestion with replay protection,
 * authoritative server-side verification, refunds, and administrative reconciliation.
 */
@Slf4j
@Service
public class PaymentService {

    private static final String REF_CHARS = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";

    private final PaymentRepository paymentRepository;
    private final PaymentTransactionRepository transactionRepository;
    private final PaymentWebhookEventRepository webhookEventRepository;
    private final BookingService bookingService;
    private final PaymentProviderRegistry providerRegistry;
    private final PaymentMapper paymentMapper;
    private final AppProperties appProperties;
    private final SecureRandom secureRandom = new SecureRandom();

    public PaymentService(
            PaymentRepository paymentRepository,
            PaymentTransactionRepository transactionRepository,
            PaymentWebhookEventRepository webhookEventRepository,
            BookingService bookingService,
            PaymentProviderRegistry providerRegistry,
            PaymentMapper paymentMapper,
            AppProperties appProperties
    ) {
        this.paymentRepository = paymentRepository;
        this.transactionRepository = transactionRepository;
        this.webhookEventRepository = webhookEventRepository;
        this.bookingService = bookingService;
        this.providerRegistry = providerRegistry;
        this.paymentMapper = paymentMapper;
        this.appProperties = appProperties;
    }

    @Transactional
    public PaymentResponse initializePayment(
            UUID userId,
            InitializePaymentRequest request,
            String idempotencyKey
    ) {
        String normalizedKey = normalizeIdempotencyKey(idempotencyKey);
        if (normalizedKey != null) {
            Optional<Payment> existingOpt = paymentRepository.findByUserIdAndIdempotencyKey(userId, normalizedKey);
            if (existingOpt.isPresent()) {
                Payment existing = existingOpt.get();
                if (!existing.getBooking().getId().equals(request.bookingId())
                        || existing.getProvider() != request.provider()) {
                    throw new ConflictException("Idempotency-Key was already used for a different payment request");
                }
                return paymentMapper.toResponse(existing);
            }
        }

        Booking booking = bookingService.loadBooking(request.bookingId());
        if (!booking.getAttendee().getId().equals(userId)) {
            throw new ForbiddenException("You do not have permission to pay for this booking");
        }
        if (booking.getStatus() != BookingStatus.PENDING) {
            throw new ConflictException("Booking is not awaiting payment (status=" + booking.getStatus() + ")");
        }
        Instant now = Instant.now();
        if (booking.getExpiresAt() != null && !booking.getExpiresAt().isAfter(now)) {
            throw new ConflictException("Booking reservation has expired");
        }
        if (booking.getGrossAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Free bookings do not require payment initialization");
        }

        PaymentProvider provider = providerRegistry.getRequiredAvailableProvider(request.provider());
        String paymentRef = generatePaymentReference();
        String returnUrl = (request.returnUrl() != null && !request.returnUrl().isBlank())
                ? request.returnUrl().trim()
                : appProperties.getFrontendUrl() + "/bookings/" + booking.getId();
        String callbackUrl = appProperties.getPayment().getCallbackBaseUrl()
                + "/api/v1/payments/webhooks/" + request.provider().name().toLowerCase();

        Payment payment = new Payment();
        payment.setBooking(booking);
        payment.setUser(booking.getAttendee());
        payment.setProvider(request.provider());
        payment.setPaymentReference(paymentRef);
        payment.setAmount(booking.getGrossAmount());
        payment.setPlatformFeeAmount(booking.getPlatformFeeAmount());
        payment.setRefundedAmount(BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP));
        payment.setCurrency(booking.getCurrency());
        payment.setStatus(PaymentStatus.INITIALIZED);
        payment.setIdempotencyKey(normalizedKey);
        payment = paymentRepository.save(payment);

        ProviderInitResult initResult = provider.initialize(new ProviderInitCommand(
                paymentRef,
                booking.getBookingReference(),
                booking.getGrossAmount(),
                booking.getCurrency(),
                booking.getAttendee().getEmail(),
                booking.getAttendee().getFullName(),
                returnUrl,
                callbackUrl
        ));

        payment.setProviderReference(initResult.providerReference());
        payment.setCheckoutUrl(initResult.checkoutUrl());
        payment.setStatus(PaymentStatus.PENDING);
        payment = paymentRepository.save(payment);

        recordTransaction(payment, PaymentTransactionType.INITIALIZE, payment.getStatus().name(),
                payment.getAmount(), payment.getProviderReference(), initResult.message());

        return paymentMapper.toResponse(payment);
    }

    @Transactional
    public PaymentResponse verifyPayment(UUID actorId, UserRole actorRole, String paymentReference) {
        Payment payment = paymentRepository.findByPaymentReferenceForUpdate(paymentReference)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));

        if (actorRole != UserRole.SUPER_ADMIN && !payment.getUser().getId().equals(actorId)) {
            throw new ForbiddenException("You do not have permission to verify this payment");
        }

        return paymentMapper.toResponse(reconcileWithProvider(payment, PaymentTransactionType.VERIFY));
    }

    @Transactional
    public void handleWebhook(
            PaymentProviderType providerType,
            Map<String, String> headers,
            String rawBody
    ) {
        PaymentProvider provider = providerRegistry.getProvider(providerType);
        if (!provider.verifyWebhookSignature(headers, rawBody)) {
            throw new UnauthorizedException("Invalid payment webhook signature");
        }

        ProviderWebhookPayload payload = provider.parseWebhook(rawBody);
        Optional<PaymentWebhookEvent> existingEvent = webhookEventRepository
                .findByProviderAndProviderEventId(providerType, payload.providerEventId());
        if (existingEvent.isPresent() && existingEvent.get().isProcessed()) {
            return;
        }

        PaymentWebhookEvent webhookEvent = existingEvent.orElseGet(PaymentWebhookEvent::new);
        webhookEvent.setProvider(providerType);
        webhookEvent.setProviderEventId(payload.providerEventId());
        webhookEvent.setPaymentReference(payload.paymentReference());
        webhookEvent.setSignatureValid(true);
        webhookEvent.setReceivedAt(Instant.now());
        webhookEvent = webhookEventRepository.save(webhookEvent);

        Payment payment = paymentRepository.findByPaymentReferenceForUpdate(payload.paymentReference())
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found for webhook reference"));

        recordTransaction(payment, PaymentTransactionType.WEBHOOK, payload.status(),
                payload.amount() != null ? payload.amount() : payment.getAmount(),
                payload.providerReference(), "Verified webhook received");

        // Always confirm transaction status directly with the provider API rather than trusting callback body alone.
        reconcileWithProvider(payment, PaymentTransactionType.VERIFY);

        webhookEvent.setProcessed(true);
        webhookEventRepository.save(webhookEvent);
    }

    @Transactional
    public PaymentResponse refundPayment(
            UUID actorId,
            UserRole actorRole,
            String paymentReference,
            RefundPaymentRequest request
    ) {
        Payment payment = paymentRepository.findByPaymentReferenceForUpdate(paymentReference)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));

        UUID eventOrganizerId = payment.getBooking().getEvent().getOrganizer().getId();
        if (actorRole != UserRole.SUPER_ADMIN && !eventOrganizerId.equals(actorId)) {
            throw new ForbiddenException("Only the event organizer or administrator can issue refunds");
        }

        if (payment.getStatus() != PaymentStatus.SUCCEEDED && payment.getStatus() != PaymentStatus.PARTIALLY_REFUNDED) {
            throw new ConflictException("Only succeeded payments can be refunded (status=" + payment.getStatus() + ")");
        }

        BigDecimal refundAmount = request.amount().setScale(4, RoundingMode.HALF_UP);
        BigDecimal remaining = payment.getAmount().subtract(payment.getRefundedAmount());
        if (refundAmount.compareTo(remaining) > 0) {
            throw new BadRequestException("Refund amount exceeds remaining refundable balance (" + remaining + ")");
        }

        PaymentProvider provider = providerRegistry.getRequiredAvailableProvider(payment.getProvider());
        ProviderRefundResult result = provider.refund(new ProviderRefundCommand(
                payment.getPaymentReference(),
                payment.getProviderReference(),
                refundAmount,
                payment.getCurrency(),
                request.reason()
        ));

        if (!result.succeeded()) {
            recordTransaction(payment, PaymentTransactionType.REFUND, "FAILED",
                    refundAmount, result.providerRefundReference(), result.message());
            throw new ConflictException("Payment provider rejected refund: " + result.message());
        }

        BigDecimal totalRefunded = payment.getRefundedAmount().add(refundAmount).setScale(4, RoundingMode.HALF_UP);
        payment.setRefundedAmount(totalRefunded);
        boolean fullRefund = totalRefunded.compareTo(payment.getAmount()) >= 0;
        payment.setStatus(fullRefund ? PaymentStatus.REFUNDED : PaymentStatus.PARTIALLY_REFUNDED);
        payment = paymentRepository.save(payment);

        recordTransaction(payment, PaymentTransactionType.REFUND, payment.getStatus().name(),
                refundAmount, result.providerRefundReference(), result.message());

        if (fullRefund) {
            bookingService.markBookingRefunded(payment.getBooking().getId(), request.reason());
        }

        return paymentMapper.toResponse(payment);
    }

    @Transactional
    public PaymentResponse reconcilePaymentAsAdmin(String paymentReference) {
        Payment payment = paymentRepository.findByPaymentReferenceForUpdate(paymentReference)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));
        return paymentMapper.toResponse(reconcileWithProvider(payment, PaymentTransactionType.RECONCILE));
    }

    @Transactional(readOnly = true)
    public PagedResponse<PaymentResponse> listMyPayments(UUID userId, Pageable pageable) {
        Page<Payment> page = paymentRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable);
        return PagedResponse.from(page.map(paymentMapper::toResponse));
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> listBookingPayments(UUID actorId, UserRole actorRole, UUID bookingId) {
        Booking booking = bookingService.loadBooking(bookingId);
        if (actorRole != UserRole.SUPER_ADMIN
                && !booking.getAttendee().getId().equals(actorId)
                && !booking.getEvent().getOrganizer().getId().equals(actorId)) {
            throw new ForbiddenException("You do not have permission to view payments for this booking");
        }
        return paymentRepository.findByBookingIdOrderByCreatedAtDesc(bookingId).stream()
                .map(paymentMapper::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public PagedResponse<PaymentResponse> listPaymentsForAdmin(PaymentStatus status, Pageable pageable) {
        Page<Payment> page = status == null
                ? paymentRepository.findAll(pageable)
                : paymentRepository.findByStatusOrderByCreatedAtDesc(status, pageable);
        return PagedResponse.from(page.map(paymentMapper::toResponse));
    }

    @Transactional(readOnly = true)
    public List<PaymentTransactionResponse> listPaymentTransactionsForAdmin(String paymentReference) {
        Payment payment = paymentRepository.findByPaymentReference(paymentReference)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));
        return transactionRepository.findByPaymentIdOrderByCreatedAtAsc(payment.getId()).stream()
                .map(paymentMapper::toTransactionResponse)
                .toList();
    }

    public Payment loadPaymentForUpdate(String paymentReference) {
        return paymentRepository.findByPaymentReferenceForUpdate(paymentReference)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));
    }

    private Payment reconcileWithProvider(Payment payment, PaymentTransactionType txType) {
        if (payment.getStatus() == PaymentStatus.SUCCEEDED
                || payment.getStatus() == PaymentStatus.REFUNDED
                || payment.getStatus() == PaymentStatus.PARTIALLY_REFUNDED) {
            return payment;
        }

        PaymentProvider provider = providerRegistry.getRequiredAvailableProvider(payment.getProvider());
        ProviderVerifyResult verify = provider.verify(payment.getPaymentReference(), payment.getProviderReference());

        if (verify.providerReference() != null && !verify.providerReference().isBlank()) {
            payment.setProviderReference(verify.providerReference());
        }

        if (verify.status() == PaymentStatus.SUCCEEDED) {
            boolean amountOk = verify.verifiedAmount() != null
                    && verify.verifiedAmount().compareTo(payment.getAmount()) >= 0;
            boolean currencyOk = verify.currency() != null
                    && verify.currency().equalsIgnoreCase(payment.getCurrency());
            if (!amountOk || !currencyOk) {
                payment.setStatus(PaymentStatus.FAILED);
                payment.setFailureReason("Verified payment amount or currency mismatch");
                payment = paymentRepository.save(payment);
                recordTransaction(payment, txType, "MISMATCH",
                        verify.verifiedAmount() != null ? verify.verifiedAmount() : BigDecimal.ZERO,
                        verify.providerReference(), "Amount or currency mismatch");
                throw new ConflictException("Verified payment amount or currency does not match booking");
            }

            payment.setStatus(PaymentStatus.SUCCEEDED);
            payment.setPaidAt(Instant.now());
            payment.setFailureReason(null);
            payment = paymentRepository.save(payment);
            recordTransaction(payment, txType, PaymentStatus.SUCCEEDED.name(),
                    verify.verifiedAmount(), verify.providerReference(), verify.message());

            try {
                bookingService.confirmPaidBooking(payment.getBooking().getId());
            } catch (ConflictException ex) {
                log.warn("Payment {} succeeded after booking {} left PENDING state: {}",
                        payment.getPaymentReference(), payment.getBooking().getId(), ex.getMessage());
                recordTransaction(payment, PaymentTransactionType.RECONCILE, "BOOKING_CONFLICT",
                        payment.getAmount(), payment.getProviderReference(), ex.getMessage());
            }
            return payment;
        }

        if (verify.status() == PaymentStatus.FAILED) {
            payment.setStatus(PaymentStatus.FAILED);
            payment.setFailureReason(verify.message());
            payment = paymentRepository.save(payment);
        }

        recordTransaction(payment, txType, verify.status().name(),
                payment.getAmount(), verify.providerReference(), verify.message());
        return payment;
    }

    private void recordTransaction(
            Payment payment,
            PaymentTransactionType type,
            String status,
            BigDecimal amount,
            String providerReference,
            String message
    ) {
        PaymentTransaction tx = new PaymentTransaction();
        tx.setPayment(payment);
        tx.setTransactionType(type);
        tx.setStatus(status);
        tx.setAmount(amount.setScale(4, RoundingMode.HALF_UP));
        tx.setCurrency(payment.getCurrency());
        tx.setProviderReference(providerReference);
        tx.setGatewayMessage(truncate(message, 500));
        transactionRepository.save(tx);
    }

    private String generatePaymentReference() {
        StringBuilder sb = new StringBuilder(16).append("PAY-");
        for (int i = 0; i < 12; i++) {
            sb.append(REF_CHARS.charAt(secureRandom.nextInt(REF_CHARS.length())));
        }
        return sb.toString();
    }

    private String normalizeIdempotencyKey(String key) {
        if (key == null) {
            return null;
        }
        String trimmed = key.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > 128) {
            throw new BadRequestException("Idempotency-Key must not exceed 128 characters");
        }
        return trimmed;
    }

    private String truncate(String value, int maxLen) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLen ? value : value.substring(0, maxLen);
    }
}
