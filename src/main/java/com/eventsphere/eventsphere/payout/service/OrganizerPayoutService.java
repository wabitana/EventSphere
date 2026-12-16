package com.eventsphere.eventsphere.payout.service;

import com.eventsphere.eventsphere.audit.service.AuditLogService;
import com.eventsphere.eventsphere.booking.entity.BookingStatus;
import com.eventsphere.eventsphere.booking.repository.BookingRepository;
import com.eventsphere.eventsphere.common.dto.PagedResponse;
import com.eventsphere.eventsphere.common.exception.BadRequestException;
import com.eventsphere.eventsphere.common.exception.ResourceNotFoundException;
import com.eventsphere.eventsphere.notification.service.NotificationService;
import com.eventsphere.eventsphere.payout.dto.CreatePayoutRequest;
import com.eventsphere.eventsphere.payout.dto.OrganizerPayoutSummaryResponse;
import com.eventsphere.eventsphere.payout.dto.PayoutRequestResponse;
import com.eventsphere.eventsphere.payout.dto.ReviewPayoutRequest;
import com.eventsphere.eventsphere.payout.entity.OrganizerPayoutRequest;
import com.eventsphere.eventsphere.payout.entity.PayoutStatus;
import com.eventsphere.eventsphere.payout.repository.OrganizerPayoutRequestRepository;
import com.eventsphere.eventsphere.user.entity.User;
import com.eventsphere.eventsphere.user.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class OrganizerPayoutService {

    private static final Set<String> ALLOWED_METHODS = Set.of(
            "TELEBIRR", "CBE_BANK", "CHAPA_BANK", "MPESA", "SWIFT_IBAN", "WISE", "STRIPE_EXPRESS", "PAYPAL"
    );

    private final OrganizerPayoutRequestRepository payoutRepository;
    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final AuditLogService auditLogService;

    public OrganizerPayoutService(
            OrganizerPayoutRequestRepository payoutRepository,
            BookingRepository bookingRepository,
            UserRepository userRepository,
            NotificationService notificationService,
            AuditLogService auditLogService
    ) {
        this.payoutRepository = payoutRepository;
        this.bookingRepository = bookingRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
        this.auditLogService = auditLogService;
    }

    @Transactional(readOnly = true)
    public OrganizerPayoutSummaryResponse getOrganizerSummary(UUID organizerId, Pageable pageable) {
        BigDecimal netEarnings = computeNetEarnings(organizerId);
        BigDecimal pendingOrApproved = zeroIfNull(
                payoutRepository.sumAmountByOrganizerAndStatuses(organizerId, List.of(PayoutStatus.PENDING, PayoutStatus.APPROVED))
        );
        BigDecimal paid = zeroIfNull(
                payoutRepository.sumAmountByOrganizerAndStatuses(organizerId, List.of(PayoutStatus.PAID))
        );
        BigDecimal available = netEarnings.subtract(pendingOrApproved).subtract(paid).max(BigDecimal.ZERO);

        Page<OrganizerPayoutRequest> page = payoutRepository.findByOrganizerIdOrderByCreatedAtDesc(organizerId, pageable);
        return new OrganizerPayoutSummaryResponse(
                netEarnings,
                pendingOrApproved,
                paid,
                available,
                "ETB",
                PagedResponse.from(page.map(this::toResponse))
        );
    }

    @Transactional
    public PayoutRequestResponse requestPayout(UUID organizerId, CreatePayoutRequest req) {
        User organizer = userRepository.findById(organizerId)
                .orElseThrow(() -> new ResourceNotFoundException("Organizer not found"));

        BigDecimal netEarnings = computeNetEarnings(organizerId);
        BigDecimal committed = zeroIfNull(
                payoutRepository.sumAmountByOrganizerAndStatuses(
                        organizerId,
                        List.of(PayoutStatus.PENDING, PayoutStatus.APPROVED, PayoutStatus.PAID)
                )
        );
        BigDecimal available = netEarnings.subtract(committed).max(BigDecimal.ZERO);
        if (req.amount().compareTo(available) > 0) {
            throw new BadRequestException("Requested payout exceeds available net balance (" + available + " ETB)");
        }

        String method = req.payoutMethod().trim().toUpperCase();
        if (!ALLOWED_METHODS.contains(method)) {
            throw new BadRequestException("Unsupported payout method: " + method);
        }

        OrganizerPayoutRequest payout = new OrganizerPayoutRequest();
        payout.setOrganizer(organizer);
        payout.setAmount(req.amount());
        payout.setCurrency("ETB");
        payout.setPayoutMethod(method);
        payout.setAccountDetails(req.accountDetails().trim());
        payout.setStatus(PayoutStatus.PENDING);

        OrganizerPayoutRequest saved = payoutRepository.saveAndFlush(payout);
        auditLogService.record(
                organizer,
                "PAYOUT_REQUESTED",
                "PAYOUT",
                saved.getId().toString(),
                "Organizer requested payout of " + saved.getAmount() + " " + saved.getCurrency() + " via " + method,
                null
        );
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public PagedResponse<PayoutRequestResponse> listAllForAdmin(PayoutStatus status, Pageable pageable) {
        Page<OrganizerPayoutRequest> page = status != null
                ? payoutRepository.findByStatusOrderByCreatedAtDesc(status, pageable)
                : payoutRepository.findAllByOrderByCreatedAtDesc(pageable);
        return PagedResponse.from(page.map(this::toResponse));
    }

    @Transactional
    public PayoutRequestResponse reviewPayout(UUID adminId, UUID payoutId, ReviewPayoutRequest req, String ipAddress) {
        User admin = userRepository.findById(adminId)
                .orElseThrow(() -> new ResourceNotFoundException("Admin not found"));
        OrganizerPayoutRequest payout = payoutRepository.findById(payoutId)
                .orElseThrow(() -> new ResourceNotFoundException("Payout request not found"));

        if (req.status() == PayoutStatus.PENDING) {
            throw new BadRequestException("Review status must be APPROVED, PAID, or REJECTED");
        }
        payout.setStatus(req.status());
        payout.setReferenceCode(req.referenceCode() != null && !req.referenceCode().isBlank() ? req.referenceCode().trim() : payout.getReferenceCode());
        payout.setAdminNotes(req.adminNotes() != null ? req.adminNotes().trim() : null);
        payout.setReviewedBy(admin);
        payout.setReviewedAt(Instant.now());

        OrganizerPayoutRequest saved = payoutRepository.saveAndFlush(payout);
        auditLogService.record(
                admin,
                "PAYOUT_" + saved.getStatus().name(),
                "PAYOUT",
                saved.getId().toString(),
                "Admin set payout " + saved.getId() + " (" + saved.getAmount() + " " + saved.getCurrency() + ") to " + saved.getStatus(),
                ipAddress
        );

        notificationService.notifyUser(
                payout.getOrganizer(),
                "PAYOUT_UPDATED",
                "Payout Request " + saved.getStatus().name(),
                "Your payout of " + saved.getAmount() + " " + saved.getCurrency() + " via "
                        + saved.getPayoutMethod() + " is now " + saved.getStatus()
                        + (saved.getReferenceCode() != null ? " (Ref: " + saved.getReferenceCode() + ")" : "."),
                "PAYOUT",
                saved.getId()
        );
        return toResponse(saved);
    }

    private BigDecimal computeNetEarnings(UUID organizerId) {
        Object[] row = bookingRepository.sumOrganizerFinancialsByStatus(organizerId, BookingStatus.CONFIRMED);
        if (row == null) {
            return BigDecimal.ZERO;
        }
        // Hibernate may wrap multi-select aggregate in Object[] inside Object[] depending on JPA provider
        Object[] values = (row.length == 1 && row[0] instanceof Object[] nested) ? nested : row;
        if (values.length < 3 || !(values[2] instanceof Number num)) {
            return BigDecimal.ZERO;
        }
        return num instanceof BigDecimal bd ? bd : BigDecimal.valueOf(num.doubleValue());
    }

    private BigDecimal zeroIfNull(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private PayoutRequestResponse toResponse(OrganizerPayoutRequest p) {
        return new PayoutRequestResponse(
                p.getId(),
                p.getOrganizer().getId(),
                p.getOrganizer().getFullName(),
                p.getOrganizer().getEmail(),
                p.getAmount(),
                p.getCurrency(),
                p.getPayoutMethod(),
                p.getAccountDetails(),
                p.getStatus(),
                p.getReferenceCode(),
                p.getAdminNotes(),
                p.getReviewedAt(),
                p.getCreatedAt()
        );
    }
}
