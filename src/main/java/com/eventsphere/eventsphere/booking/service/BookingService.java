package com.eventsphere.eventsphere.booking.service;

import com.eventsphere.eventsphere.booking.dto.BookingDetailResponse;
import com.eventsphere.eventsphere.booking.dto.BookingLineRequest;
import com.eventsphere.eventsphere.booking.dto.BookingSummaryResponse;
import com.eventsphere.eventsphere.booking.dto.CreateBookingRequest;
import com.eventsphere.eventsphere.booking.entity.Booking;
import com.eventsphere.eventsphere.booking.entity.BookingItem;
import com.eventsphere.eventsphere.booking.entity.BookingStatus;
import com.eventsphere.eventsphere.booking.event.BookingCancelledEvent;
import com.eventsphere.eventsphere.booking.event.BookingConfirmedEvent;
import com.eventsphere.eventsphere.booking.event.BookingRefundedEvent;
import com.eventsphere.eventsphere.booking.mapper.BookingMapper;
import com.eventsphere.eventsphere.booking.repository.BookingRepository;
import com.eventsphere.eventsphere.common.dto.PagedResponse;
import com.eventsphere.eventsphere.common.exception.BadRequestException;
import com.eventsphere.eventsphere.common.exception.ConflictException;
import com.eventsphere.eventsphere.common.exception.ForbiddenException;
import com.eventsphere.eventsphere.common.exception.ResourceNotFoundException;
import com.eventsphere.eventsphere.common.repository.PlatformSettingRepository;
import com.eventsphere.eventsphere.event.entity.Event;
import com.eventsphere.eventsphere.event.entity.EventStatus;
import com.eventsphere.eventsphere.event.service.EventService;
import com.eventsphere.eventsphere.promo.service.PromoCodeService;
import com.eventsphere.eventsphere.ticket.entity.TicketCategoryType;
import com.eventsphere.eventsphere.ticket.entity.TicketType;
import com.eventsphere.eventsphere.ticket.service.TicketInventoryService;
import com.eventsphere.eventsphere.user.entity.User;
import com.eventsphere.eventsphere.user.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Manages booking reservations, idempotency, server-side pricing/fees, expiration,
 * confirmation, and cancellation.
 */
@Service
public class BookingService {

    private static final BigDecimal BPS_DIVISOR = new BigDecimal("10000");
    private static final int DEFAULT_FEE_BPS = 500;
    private static final long DEFAULT_RESERVATION_TTL_MINUTES = 15L;
    private static final String REF_CHARS = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final DateTimeFormatter REF_DATE_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd").withZone(ZoneOffset.UTC);

    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;
    private final PlatformSettingRepository platformSettingRepository;
    private final EventService eventService;
    private final TicketInventoryService ticketInventoryService;
    private final BookingMapper bookingMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final PromoCodeService promoCodeService;
    private final SecureRandom secureRandom = new SecureRandom();

    public BookingService(
            BookingRepository bookingRepository,
            UserRepository userRepository,
            PlatformSettingRepository platformSettingRepository,
            EventService eventService,
            TicketInventoryService ticketInventoryService,
            BookingMapper bookingMapper,
            ApplicationEventPublisher eventPublisher
    ) {
        this(bookingRepository, userRepository, platformSettingRepository, eventService,
                ticketInventoryService, bookingMapper, eventPublisher, null);
    }

    @Autowired
    public BookingService(
            BookingRepository bookingRepository,
            UserRepository userRepository,
            PlatformSettingRepository platformSettingRepository,
            EventService eventService,
            TicketInventoryService ticketInventoryService,
            BookingMapper bookingMapper,
            ApplicationEventPublisher eventPublisher,
            PromoCodeService promoCodeService
    ) {
        this.bookingRepository = bookingRepository;
        this.userRepository = userRepository;
        this.platformSettingRepository = platformSettingRepository;
        this.eventService = eventService;
        this.ticketInventoryService = ticketInventoryService;
        this.bookingMapper = bookingMapper;
        this.eventPublisher = eventPublisher;
        this.promoCodeService = promoCodeService;
    }

    @Transactional
    public BookingDetailResponse createBooking(
            UUID attendeeId,
            CreateBookingRequest request,
            String idempotencyKey
    ) {
        String normalizedKey = normalizeIdempotencyKey(idempotencyKey);
        Map<UUID, Integer> requestedQuantities = aggregateItems(request);

        if (normalizedKey != null) {
            Optional<Booking> existingOpt = bookingRepository.findByAttendeeIdAndIdempotencyKey(attendeeId, normalizedKey);
            if (existingOpt.isPresent()) {
                return verifyMatchingIdempotentBooking(existingOpt.get(), request.eventId(), requestedQuantities);
            }
        }

        User attendee = userRepository.findById(attendeeId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Event event = eventService.loadEvent(request.eventId());
        Instant now = Instant.now();
        validateEventBookable(event, now);

        Map<UUID, TicketType> reservedTiers = ticketInventoryService.reserveTickets(
                event.getId(),
                requestedQuantities,
                now
        );

        Booking booking = new Booking();
        booking.setBookingReference(generateUniqueReference(now));
        booking.setAttendee(attendee);
        booking.setEvent(event);
        booking.setCurrency(event.getCurrency());
        booking.setIdempotencyKey(normalizedKey);

        BigDecimal grossAmount = BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        boolean allFreeTiers = true;

        for (Map.Entry<UUID, Integer> entry : requestedQuantities.entrySet()) {
            TicketType tier = reservedTiers.get(entry.getKey());
            int quantity = entry.getValue();
            if (tier.getCategoryType() != TicketCategoryType.FREE) {
                allFreeTiers = false;
            }

            BigDecimal unitPrice = tier.getPrice().setScale(4, RoundingMode.HALF_UP);
            BigDecimal subtotal = unitPrice.multiply(BigDecimal.valueOf(quantity)).setScale(4, RoundingMode.HALF_UP);
            grossAmount = grossAmount.add(subtotal);

            BookingItem item = new BookingItem();
            item.setTicketType(tier);
            item.setQuantity(quantity);
            item.setUnitPrice(unitPrice);
            item.setSubtotal(subtotal);
            item.setCurrency(tier.getCurrency());
            booking.addItem(item);
        }

        BigDecimal discountAmount = BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        if (request.promoCode() != null && !request.promoCode().isBlank() && promoCodeService != null) {
            PromoCodeService.AppliedPromo applied = promoCodeService.applyPromoForUpdate(
                    event.getId(), request.promoCode(), grossAmount, now
            );
            booking.setPromoCode(applied.code());
            discountAmount = applied.discountAmount();
            grossAmount = grossAmount.subtract(discountAmount).max(BigDecimal.ZERO).setScale(4, RoundingMode.HALF_UP);
        }
        booking.setDiscountAmount(discountAmount);

        BigDecimal feeAmount = calculatePlatformFee(grossAmount);
        BigDecimal netAmount = grossAmount.subtract(feeAmount).setScale(4, RoundingMode.HALF_UP);

        booking.setGrossAmount(grossAmount);
        booking.setPlatformFeeAmount(feeAmount);
        booking.setNetAmount(netAmount);

        if (grossAmount.compareTo(BigDecimal.ZERO) == 0 && (allFreeTiers || discountAmount.compareTo(BigDecimal.ZERO) > 0)) {
            booking.setStatus(BookingStatus.CONFIRMED);
            booking.setConfirmedAt(now);
            booking.setExpiresAt(null);
        } else {
            long ttlMinutes = resolveReservationTtlMinutes();
            booking.setStatus(BookingStatus.PENDING);
            booking.setExpiresAt(now.plusSeconds(ttlMinutes * 60));
        }

        Booking saved = bookingRepository.save(booking);
        if (saved.getStatus() == BookingStatus.CONFIRMED) {
            eventPublisher.publishEvent(new BookingConfirmedEvent(
                    saved.getId(),
                    event.getId(),
                    attendee.getId()
            ));
        }

        return bookingMapper.toDetail(saved);
    }

    @Transactional(readOnly = true)
    public PagedResponse<BookingSummaryResponse> listMyBookings(UUID attendeeId, Pageable pageable) {
        Page<Booking> page = bookingRepository.findByAttendeeIdOrderByCreatedAtDesc(attendeeId, pageable);
        return PagedResponse.from(page.map(bookingMapper::toSummary));
    }

    @Transactional(readOnly = true)
    public BookingDetailResponse getMyBooking(UUID attendeeId, UUID bookingId) {
        Booking booking = loadBooking(bookingId);
        if (!booking.getAttendee().getId().equals(attendeeId)) {
            throw new ForbiddenException("You do not have access to this booking");
        }
        return bookingMapper.toDetail(booking);
    }

    @Transactional(readOnly = true)
    public PagedResponse<BookingSummaryResponse> listOrganizerEventBookings(
            UUID organizerId,
            UUID eventId,
            Pageable pageable
    ) {
        eventService.loadOwnedEvent(organizerId, eventId);
        Page<Booking> page = bookingRepository.findByEventIdOrderByCreatedAtDesc(eventId, pageable);
        return PagedResponse.from(page.map(bookingMapper::toSummary));
    }

    @Transactional(readOnly = true)
    public String exportOrganizerBookingsCsv(UUID organizerId, UUID eventId) {
        eventService.loadOwnedEvent(organizerId, eventId);
        StringBuilder csv = new StringBuilder("Booking Ref,Attendee,Email,Status,Promo Code,Discount,Gross,Fee,Net,Currency,Confirmed At,Created At\n");
        for (Booking b : bookingRepository.findByEventIdOrderByCreatedAtDesc(eventId, Pageable.ofSize(2000))) {
            csv.append(b.getBookingReference()).append(',')
                    .append(csvEscape(b.getAttendee().getFullName())).append(',')
                    .append(csvEscape(b.getAttendee().getEmail())).append(',')
                    .append(b.getStatus().name()).append(',')
                    .append(csvEscape(b.getPromoCode())).append(',')
                    .append(b.getDiscountAmount()).append(',')
                    .append(b.getGrossAmount()).append(',')
                    .append(b.getPlatformFeeAmount()).append(',')
                    .append(b.getNetAmount()).append(',')
                    .append(b.getCurrency()).append(',')
                    .append(b.getConfirmedAt() != null ? b.getConfirmedAt().toString() : "").append(',')
                    .append(b.getCreatedAt() != null ? b.getCreatedAt().toString() : "")
                    .append('\n');
        }
        return csv.toString();
    }

    @Transactional(readOnly = true)
    public PagedResponse<BookingSummaryResponse> listAllBookingsForAdmin(Pageable pageable) {
        return PagedResponse.from(bookingRepository.findAll(pageable).map(bookingMapper::toSummary));
    }

    @Transactional
    public BookingDetailResponse cancelBookingAsAdmin(UUID bookingId, String reason) {
        Booking booking = bookingRepository.findByIdForUpdate(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));
        if (booking.getStatus() == BookingStatus.CANCELLED
                || booking.getStatus() == BookingStatus.EXPIRED
                || booking.getStatus() == BookingStatus.REFUNDED) {
            throw new ConflictException("Booking cannot be cancelled in its current status: " + booking.getStatus());
        }
        Instant now = Instant.now();
        boolean wasConfirmed = booking.getStatus() == BookingStatus.CONFIRMED;
        booking.setStatus(BookingStatus.CANCELLED);
        booking.setCancelledAt(now);
        booking.setCancellationReason(trimToNull(reason));
        booking.setExpiresAt(null);
        ticketInventoryService.releaseTickets(extractQuantities(booking));
        Booking saved = bookingRepository.save(booking);
        if (wasConfirmed) {
            eventPublisher.publishEvent(new BookingCancelledEvent(
                    saved.getId(), saved.getEvent().getId(), saved.getAttendee().getId()
            ));
        }
        return bookingMapper.toDetail(saved);
    }

    private String csvEscape(String v) {
        if (v == null) return "\"\"";
        return "\"" + v.replace("\"", "\"\"") + "\"";
    }

    @Transactional
    public BookingDetailResponse cancelMyBooking(UUID attendeeId, UUID bookingId, String reason) {
        Booking booking = bookingRepository.findByIdForUpdate(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));

        if (!booking.getAttendee().getId().equals(attendeeId)) {
            throw new ForbiddenException("You do not have access to this booking");
        }

        Instant now = Instant.now();
        if (booking.getStatus() == BookingStatus.CANCELLED
                || booking.getStatus() == BookingStatus.EXPIRED
                || booking.getStatus() == BookingStatus.REFUNDED) {
            throw new ConflictException("Booking cannot be cancelled in its current status: " + booking.getStatus());
        }
        if (!now.isBefore(booking.getEvent().getStartAt())) {
            throw new ConflictException("Bookings cannot be cancelled after the event has started");
        }
        if (booking.getStatus() == BookingStatus.CONFIRMED
                && booking.getGrossAmount().compareTo(BigDecimal.ZERO) > 0) {
            throw new ConflictException("Paid confirmed bookings must be cancelled through the refund workflow");
        }

        boolean wasConfirmed = booking.getStatus() == BookingStatus.CONFIRMED;
        booking.setStatus(BookingStatus.CANCELLED);
        booking.setCancelledAt(now);
        booking.setCancellationReason(trimToNull(reason));
        booking.setExpiresAt(null);

        ticketInventoryService.releaseTickets(extractQuantities(booking));
        Booking saved = bookingRepository.save(booking);
        if (wasConfirmed) {
            eventPublisher.publishEvent(new BookingCancelledEvent(
                    saved.getId(),
                    saved.getEvent().getId(),
                    saved.getAttendee().getId()
            ));
        }
        return bookingMapper.toDetail(saved);
    }

    @Transactional
    public Booking confirmPaidBooking(UUID bookingId) {
        Booking booking = bookingRepository.findByIdForUpdate(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));

        if (booking.getStatus() == BookingStatus.CONFIRMED) {
            return booking;
        }
        if (booking.getStatus() != BookingStatus.PENDING) {
            throw new ConflictException("Booking is no longer pending confirmation (status=" + booking.getStatus() + ")");
        }

        Instant now = Instant.now();
        booking.setStatus(BookingStatus.CONFIRMED);
        booking.setConfirmedAt(now);
        booking.setExpiresAt(null);

        Booking saved = bookingRepository.save(booking);
        eventPublisher.publishEvent(new BookingConfirmedEvent(
                saved.getId(),
                saved.getEvent().getId(),
                saved.getAttendee().getId()
        ));
        return saved;
    }

    @Transactional
    public Booking markBookingRefunded(UUID bookingId, String reason) {
        Booking booking = bookingRepository.findByIdForUpdate(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));
        if (booking.getStatus() == BookingStatus.REFUNDED) {
            return booking;
        }
        booking.setStatus(BookingStatus.REFUNDED);
        booking.setCancelledAt(Instant.now());
        booking.setCancellationReason(trimToNull(reason));
        Booking saved = bookingRepository.save(booking);
        eventPublisher.publishEvent(new BookingRefundedEvent(
                saved.getId(),
                saved.getEvent().getId(),
                saved.getAttendee().getId()
        ));
        return saved;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean expireBookingIfPending(UUID bookingId, Instant now) {
        Booking booking = bookingRepository.findByIdForUpdate(bookingId).orElse(null);
        if (booking == null || booking.getStatus() != BookingStatus.PENDING) {
            return false;
        }
        if (booking.getExpiresAt() == null || !booking.getExpiresAt().isBefore(now)) {
            return false;
        }

        booking.setStatus(BookingStatus.EXPIRED);
        bookingRepository.save(booking);
        ticketInventoryService.releaseTickets(extractQuantities(booking));
        return true;
    }

    public Booking loadBooking(UUID bookingId) {
        return bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));
    }

    private void validateEventBookable(Event event, Instant now) {
        if (event.getStatus() != EventStatus.PUBLISHED) {
            throw new ConflictException("Event is not open for booking");
        }
        if (now.isAfter(event.getRegistrationDeadline())) {
            throw new ConflictException("Registration deadline for this event has passed");
        }
        if (!now.isBefore(event.getEndAt())) {
            throw new ConflictException("Event has already ended");
        }
    }

    private Map<UUID, Integer> aggregateItems(CreateBookingRequest request) {
        Map<UUID, Integer> aggregated = new LinkedHashMap<>();
        for (BookingLineRequest line : request.items()) {
            aggregated.merge(line.ticketTypeId(), line.quantity(), Integer::sum);
        }
        return aggregated;
    }

    private BookingDetailResponse verifyMatchingIdempotentBooking(
            Booking existing,
            UUID requestedEventId,
            Map<UUID, Integer> requestedQuantities
    ) {
        Map<UUID, Integer> existingQuantities = extractQuantities(existing);
        if (!existing.getEvent().getId().equals(requestedEventId) || !existingQuantities.equals(requestedQuantities)) {
            throw new ConflictException("Idempotency-Key was already used for a different booking request");
        }
        return bookingMapper.toDetail(existing);
    }

    private Map<UUID, Integer> extractQuantities(Booking booking) {
        return booking.getItems().stream()
                .collect(Collectors.toMap(
                        item -> item.getTicketType().getId(),
                        BookingItem::getQuantity,
                        Integer::sum,
                        LinkedHashMap::new
                ));
    }

    private BigDecimal calculatePlatformFee(BigDecimal grossAmount) {
        if (grossAmount.compareTo(BigDecimal.ZERO) == 0) {
            return BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        }
        int feeBps = platformSettingRepository.findBySettingKey("platform.fee.bps")
                .map(s -> parseIntOrDefault(s.getSettingValue(), DEFAULT_FEE_BPS))
                .orElse(DEFAULT_FEE_BPS);
        if (feeBps <= 0) {
            return BigDecimal.ZERO.setScale(4, RoundingMode.HALF_UP);
        }
        return grossAmount
                .multiply(BigDecimal.valueOf(feeBps))
                .divide(BPS_DIVISOR, 4, RoundingMode.HALF_UP);
    }

    private long resolveReservationTtlMinutes() {
        return platformSettingRepository.findBySettingKey("booking.reservation.ttl.minutes")
                .map(s -> Math.max(1L, parseLongOrDefault(s.getSettingValue(), DEFAULT_RESERVATION_TTL_MINUTES)))
                .orElse(DEFAULT_RESERVATION_TTL_MINUTES);
    }

    private String generateUniqueReference(Instant now) {
        String datePart = REF_DATE_FORMAT.format(now);
        StringBuilder sb = new StringBuilder(19).append("ES-").append(datePart).append('-');
        for (int i = 0; i < 8; i++) {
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

    private int parseIntOrDefault(String value, int fallback) {
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private long parseLongOrDefault(String value, long fallback) {
        try {
            return Long.parseLong(value.trim());
        } catch (NumberFormatException ex) {
            return fallback;
        }
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
