package com.eventsphere.eventsphere.ticket.service;

import com.eventsphere.eventsphere.booking.entity.Booking;
import com.eventsphere.eventsphere.booking.entity.BookingItem;
import com.eventsphere.eventsphere.booking.entity.BookingStatus;
import com.eventsphere.eventsphere.booking.event.BookingCancelledEvent;
import com.eventsphere.eventsphere.booking.event.BookingConfirmedEvent;
import com.eventsphere.eventsphere.booking.event.BookingRefundedEvent;
import com.eventsphere.eventsphere.booking.service.BookingService;
import com.eventsphere.eventsphere.common.dto.PagedResponse;
import com.eventsphere.eventsphere.common.exception.BadRequestException;
import com.eventsphere.eventsphere.common.exception.ConflictException;
import com.eventsphere.eventsphere.common.exception.ForbiddenException;
import com.eventsphere.eventsphere.common.exception.ResourceNotFoundException;
import com.eventsphere.eventsphere.event.service.EventService;
import com.eventsphere.eventsphere.notification.service.NotificationService;
import com.eventsphere.eventsphere.qr.service.QrCodeImageService;
import com.eventsphere.eventsphere.qr.service.QrCryptoService;
import com.eventsphere.eventsphere.ticket.dto.IssuedTicketResponse;
import com.eventsphere.eventsphere.ticket.dto.TicketTransferResponse;
import com.eventsphere.eventsphere.ticket.entity.IssuedTicket;
import com.eventsphere.eventsphere.ticket.entity.IssuedTicketStatus;
import com.eventsphere.eventsphere.ticket.entity.TicketTransfer;
import com.eventsphere.eventsphere.ticket.event.TicketsIssuedEvent;
import com.eventsphere.eventsphere.ticket.mapper.IssuedTicketMapper;
import com.eventsphere.eventsphere.ticket.repository.IssuedTicketRepository;
import com.eventsphere.eventsphere.ticket.repository.TicketTransferRepository;
import com.eventsphere.eventsphere.user.entity.User;
import com.eventsphere.eventsphere.user.entity.UserStatus;
import com.eventsphere.eventsphere.user.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Issues unique cryptographic digital tickets upon booking confirmation, renders QR codes,
 * and enforces attendee ownership on ticket retrieval and download.
 */
@Service
public class IssuedTicketService {

    private static final String SERIAL_CHARS = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";

    private final IssuedTicketRepository issuedTicketRepository;
    private final BookingService bookingService;
    private final EventService eventService;
    private final QrCryptoService qrCryptoService;
    private final QrCodeImageService qrCodeImageService;
    private final IssuedTicketMapper issuedTicketMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final UserRepository userRepository;
    private final TicketTransferRepository ticketTransferRepository;
    private final NotificationService notificationService;
    private final SecureRandom secureRandom = new SecureRandom();

    public IssuedTicketService(
            IssuedTicketRepository issuedTicketRepository,
            BookingService bookingService,
            EventService eventService,
            QrCryptoService qrCryptoService,
            QrCodeImageService qrCodeImageService,
            IssuedTicketMapper issuedTicketMapper,
            ApplicationEventPublisher eventPublisher
    ) {
        this(issuedTicketRepository, bookingService, eventService, qrCryptoService,
                qrCodeImageService, issuedTicketMapper, eventPublisher, null, null, null);
    }

    @Autowired
    public IssuedTicketService(
            IssuedTicketRepository issuedTicketRepository,
            BookingService bookingService,
            EventService eventService,
            QrCryptoService qrCryptoService,
            QrCodeImageService qrCodeImageService,
            IssuedTicketMapper issuedTicketMapper,
            ApplicationEventPublisher eventPublisher,
            UserRepository userRepository,
            TicketTransferRepository ticketTransferRepository,
            NotificationService notificationService
    ) {
        this.issuedTicketRepository = issuedTicketRepository;
        this.bookingService = bookingService;
        this.eventService = eventService;
        this.qrCryptoService = qrCryptoService;
        this.qrCodeImageService = qrCodeImageService;
        this.issuedTicketMapper = issuedTicketMapper;
        this.eventPublisher = eventPublisher;
        this.userRepository = userRepository;
        this.ticketTransferRepository = ticketTransferRepository;
        this.notificationService = notificationService;
    }

    @EventListener
    @Transactional
    public void onBookingConfirmed(BookingConfirmedEvent event) {
        issueTicketsForBooking(event.bookingId());
    }

    @EventListener
    @Transactional
    public void onBookingRefunded(BookingRefundedEvent event) {
        updateBookingTicketsStatus(event.bookingId(), IssuedTicketStatus.REFUNDED);
    }

    @EventListener
    @Transactional
    public void onBookingCancelled(BookingCancelledEvent event) {
        updateBookingTicketsStatus(event.bookingId(), IssuedTicketStatus.CANCELLED);
    }

    @Transactional
    public List<IssuedTicket> issueTicketsForBooking(UUID bookingId) {
        List<IssuedTicket> existing = issuedTicketRepository.findByBookingId(bookingId);
        if (!existing.isEmpty()) {
            return existing;
        }

        Booking booking = bookingService.loadBooking(bookingId);
        if (booking.getStatus() != BookingStatus.CONFIRMED) {
            return List.of();
        }

        Instant now = Instant.now();
        List<IssuedTicket> toSave = new ArrayList<>();

        for (BookingItem item : booking.getItems()) {
            for (int i = 0; i < item.getQuantity(); i++) {
                String serial = generateTicketSerial();
                String signedPayload = qrCryptoService.createSignedPayload(serial);
                String tokenHash = qrCryptoService.hashPayload(signedPayload);

                IssuedTicket ticket = new IssuedTicket();
                ticket.setBooking(booking);
                ticket.setBookingItem(item);
                ticket.setEvent(booking.getEvent());
                ticket.setTicketType(item.getTicketType());
                ticket.setAttendee(booking.getAttendee());
                ticket.setTicketSerial(serial);
                ticket.setQrPayload(signedPayload);
                ticket.setQrTokenHash(tokenHash);
                ticket.setStatus(IssuedTicketStatus.VALID);
                ticket.setIssuedAt(now);
                toSave.add(ticket);
            }
        }

        List<IssuedTicket> saved = issuedTicketRepository.saveAll(toSave);
        if (!saved.isEmpty()) {
            eventPublisher.publishEvent(new TicketsIssuedEvent(
                    booking.getId(),
                    booking.getEvent().getId(),
                    booking.getAttendee().getId(),
                    saved.size()
            ));
        }
        return saved;
    }

    @Transactional(readOnly = true)
    public PagedResponse<IssuedTicketResponse> listMyTickets(UUID attendeeId, Pageable pageable) {
        Page<IssuedTicket> page = issuedTicketRepository.findByAttendeeIdOrderByIssuedAtDesc(attendeeId, pageable);
        return PagedResponse.from(page.map(issuedTicketMapper::toResponse));
    }

    @Transactional(readOnly = true)
    public IssuedTicketResponse getMyTicket(UUID attendeeId, UUID ticketId) {
        return issuedTicketMapper.toResponse(loadOwnedTicket(attendeeId, ticketId));
    }

    @Transactional(readOnly = true)
    public QrTicketDownload getMyTicketQrPng(UUID attendeeId, UUID ticketId) {
        IssuedTicket ticket = loadOwnedTicket(attendeeId, ticketId);
        byte[] png = qrCodeImageService.renderPng(ticket.getQrPayload());
        return new QrTicketDownload(png, ticket.getTicketSerial());
    }

    @Transactional(readOnly = true)
    public PagedResponse<IssuedTicketResponse> listEventTicketsForOrganizer(
            UUID organizerId,
            UUID eventId,
            Pageable pageable
    ) {
        eventService.loadOwnedEvent(organizerId, eventId);
        Page<IssuedTicket> page = issuedTicketRepository.findByEventIdOrderByIssuedAtDesc(eventId, pageable);
        return PagedResponse.from(page.map(issuedTicketMapper::toResponse));
    }

    @Transactional
    public TicketTransferResponse transferTicket(UUID ownerId, UUID ticketId, String recipientEmail) {
        IssuedTicket ticket = loadOwnedTicket(ownerId, ticketId);
        if (ticket.getStatus() != IssuedTicketStatus.VALID) {
            throw new ConflictException("Only VALID unused tickets can be transferred");
        }
        Instant now = Instant.now();
        if (ticket.getEvent().getEndAt().isBefore(now)) {
            throw new ConflictException("Cannot transfer a ticket after the event has ended");
        }
        String normalizedEmail = recipientEmail.trim().toLowerCase();
        User recipient = userRepository.findByEmailIgnoreCase(normalizedEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Recipient user not found with email: " + normalizedEmail));
        if (recipient.getId().equals(ownerId)) {
            throw new BadRequestException("You cannot transfer a ticket to yourself");
        }
        if (recipient.getStatus() != UserStatus.ACTIVE) {
            throw new ConflictException("Recipient account must be active to receive a ticket");
        }

        User previousOwner = ticket.getAttendee();
        String previousSerial = ticket.getTicketSerial();
        String newSerial = generateTicketSerial();
        String newQrPayload = qrCryptoService.createSignedPayload(newSerial);
        String newTokenHash = qrCryptoService.hashPayload(newQrPayload);

        ticket.setAttendee(recipient);
        ticket.setTicketSerial(newSerial);
        ticket.setQrPayload(newQrPayload);
        ticket.setQrTokenHash(newTokenHash);
        ticket.setIssuedAt(now);
        issuedTicketRepository.save(ticket);

        if (ticketTransferRepository != null) {
            TicketTransfer transfer = new TicketTransfer();
            transfer.setIssuedTicket(ticket);
            transfer.setFromUser(previousOwner);
            transfer.setToUser(recipient);
            transfer.setPreviousSerial(previousSerial);
            transfer.setNewSerial(newSerial);
            transfer.setTransferredAt(now);
            ticketTransferRepository.save(transfer);
        }

        if (notificationService != null) {
            notificationService.notifyUser(
                    recipient,
                    "TICKET_RECEIVED",
                    "Ticket Transferred to You: " + ticket.getEvent().getTitle(),
                    previousOwner.getFullName() + " transferred ticket " + newSerial + " for "
                            + ticket.getEvent().getTitle() + " to your account.",
                    "TICKET",
                    ticket.getId()
            );
            notificationService.notifyUser(
                    previousOwner,
                    "TICKET_TRANSFERRED",
                    "Ticket Transferred: " + previousSerial,
                    "Your ticket " + previousSerial + " was transferred to " + recipient.getEmail()
                            + ". Your previous QR code has been deactivated.",
                    "TICKET",
                    ticket.getId()
            );
        }

        return new TicketTransferResponse(
                ticket.getId(),
                previousSerial,
                newSerial,
                recipient.getEmail(),
                recipient.getFullName(),
                now
        );
    }

    @Transactional
    public void resendTicketPassEmail(UUID requesterId, boolean organizerOverride, UUID ticketId) {
        IssuedTicket ticket = issuedTicketRepository.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket not found"));
        if (organizerOverride) {
            if (!ticket.getEvent().getOrganizer().getId().equals(requesterId)) {
                throw new ForbiddenException("You do not own this event");
            }
        } else if (!ticket.getAttendee().getId().equals(requesterId)) {
            throw new ForbiddenException("You do not have permission to access this ticket");
        }
        if (notificationService != null) {
            notificationService.notifyUser(
                    ticket.getAttendee(),
                    "TICKET_PASS_RESENT",
                    "Your EventSphere Ticket Pass: " + ticket.getTicketSerial(),
                    "Event: " + ticket.getEvent().getTitle()
                            + "\nTier: " + ticket.getTicketType().getName()
                            + "\nTicket Serial: " + ticket.getTicketSerial()
                            + "\nPresent your QR pass at the event entrance (My Tickets in EventSphere).",
                    "TICKET",
                    ticket.getId()
            );
        }
    }

    private void updateBookingTicketsStatus(UUID bookingId, IssuedTicketStatus newStatus) {
        List<IssuedTicket> tickets = issuedTicketRepository.findByBookingId(bookingId);
        for (IssuedTicket ticket : tickets) {
            if (ticket.getStatus() == IssuedTicketStatus.VALID) {
                ticket.setStatus(newStatus);
            }
        }
        if (!tickets.isEmpty()) {
            issuedTicketRepository.saveAll(tickets);
        }
    }

    private IssuedTicket loadOwnedTicket(UUID attendeeId, UUID ticketId) {
        IssuedTicket ticket = issuedTicketRepository.findById(ticketId)
                .orElseThrow(() -> new ResourceNotFoundException("Ticket not found"));
        if (!ticket.getAttendee().getId().equals(attendeeId)) {
            throw new ForbiddenException("You do not have permission to access this ticket");
        }
        return ticket;
    }

    private String generateTicketSerial() {
        StringBuilder sb = new StringBuilder(17).append("ES-TKT-");
        for (int i = 0; i < 10; i++) {
            sb.append(SERIAL_CHARS.charAt(secureRandom.nextInt(SERIAL_CHARS.length())));
        }
        return sb.toString();
    }

    public record QrTicketDownload(byte[] pngBytes, String ticketSerial) {
    }
}
