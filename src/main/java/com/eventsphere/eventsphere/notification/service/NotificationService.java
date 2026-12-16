package com.eventsphere.eventsphere.notification.service;

import com.eventsphere.eventsphere.booking.entity.Booking;
import com.eventsphere.eventsphere.booking.event.BookingCancelledEvent;
import com.eventsphere.eventsphere.booking.event.BookingConfirmedEvent;
import com.eventsphere.eventsphere.booking.event.BookingRefundedEvent;
import com.eventsphere.eventsphere.booking.repository.BookingRepository;
import com.eventsphere.eventsphere.common.dto.PagedResponse;
import com.eventsphere.eventsphere.common.exception.ForbiddenException;
import com.eventsphere.eventsphere.common.exception.ResourceNotFoundException;
import com.eventsphere.eventsphere.notification.dto.NotificationResponse;
import com.eventsphere.eventsphere.notification.entity.Notification;
import com.eventsphere.eventsphere.notification.entity.NotificationChannel;
import com.eventsphere.eventsphere.notification.repository.NotificationRepository;
import com.eventsphere.eventsphere.ticket.event.TicketsIssuedEvent;
import com.eventsphere.eventsphere.user.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Instant;
import java.util.UUID;

/**
 * Manages in-app notifications and triggers asynchronous email notifications for booking,
 * payment, ticket delivery, cancellation, refund, and event reminder lifecycles.
 */
@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final BookingRepository bookingRepository;
    private final NotificationEmailSender emailSender;

    public NotificationService(
            NotificationRepository notificationRepository,
            BookingRepository bookingRepository,
            NotificationEmailSender emailSender
    ) {
        this.notificationRepository = notificationRepository;
        this.bookingRepository = bookingRepository;
        this.emailSender = emailSender;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onBookingConfirmed(BookingConfirmedEvent event) {
        bookingRepository.findById(event.bookingId()).ifPresent(booking -> {
            notifyAndEmail(
                    booking.getAttendee(),
                    "BOOKING_CONFIRMED",
                    "Booking Confirmed: " + booking.getEvent().getTitle(),
                    "Your booking " + booking.getBookingReference() + " for " + booking.getEvent().getTitle()
                            + " is confirmed. Total: " + booking.getGrossAmount() + " " + booking.getCurrency() + ".",
                    "BOOKING",
                    booking.getId()
            );

            notifyAndEmail(
                    booking.getEvent().getOrganizer(),
                    "ORGANIZER_NEW_BOOKING",
                    "New Booking for " + booking.getEvent().getTitle(),
                    "Booking " + booking.getBookingReference() + " was confirmed ("
                            + booking.getGrossAmount() + " " + booking.getCurrency() + ").",
                    "EVENT",
                    booking.getEvent().getId()
            );
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onTicketsIssued(TicketsIssuedEvent event) {
        bookingRepository.findById(event.bookingId()).ifPresent(booking -> notifyAndEmail(
                booking.getAttendee(),
                "TICKETS_ISSUED",
                "Your EventSphere Tickets Are Ready",
                event.ticketCount() + " digital QR ticket(s) have been issued for "
                        + booking.getEvent().getTitle() + " (Booking " + booking.getBookingReference() + ").",
                "BOOKING",
                booking.getId()
        ));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onBookingCancelled(BookingCancelledEvent event) {
        bookingRepository.findById(event.bookingId()).ifPresent(booking -> notifyAndEmail(
                booking.getAttendee(),
                "BOOKING_CANCELLED",
                "Booking Cancelled: " + booking.getEvent().getTitle(),
                "Your booking " + booking.getBookingReference() + " has been cancelled.",
                "BOOKING",
                booking.getId()
        ));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onBookingRefunded(BookingRefundedEvent event) {
        bookingRepository.findById(event.bookingId()).ifPresent(booking -> notifyAndEmail(
                booking.getAttendee(),
                "BOOKING_REFUNDED",
                "Refund Processed: " + booking.getEvent().getTitle(),
                "Your booking " + booking.getBookingReference() + " has been refunded.",
                "BOOKING",
                booking.getId()
        ));
    }

    @Transactional
    public void sendEventReminderIfNotSent(Booking booking) {
        UUID attendeeId = booking.getAttendee().getId();
        UUID eventId = booking.getEvent().getId();
        if (notificationRepository.existsByUserIdAndNotificationTypeAndReferenceId(attendeeId, "EVENT_REMINDER", eventId)) {
            return;
        }
        notifyAndEmail(
                booking.getAttendee(),
                "EVENT_REMINDER",
                "Upcoming Event Reminder: " + booking.getEvent().getTitle(),
                "Reminder: " + booking.getEvent().getTitle() + " starts at " + booking.getEvent().getStartAt()
                        + " (" + booking.getEvent().getTimezone() + "). Please have your QR ticket ready.",
                "EVENT",
                eventId
        );
    }

    @Transactional(readOnly = true)
    public PagedResponse<NotificationResponse> listMyNotifications(UUID userId, Pageable pageable) {
        Page<Notification> page = notificationRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable);
        return PagedResponse.from(page.map(this::toResponse));
    }

    @Transactional(readOnly = true)
    public long countUnread(UUID userId) {
        return notificationRepository.countByUserIdAndReadFalse(userId);
    }

    @Transactional
    public NotificationResponse markAsRead(UUID userId, UUID notificationId) {
        Notification notification = notificationRepository.findById(notificationId)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found"));
        if (!notification.getUser().getId().equals(userId)) {
            throw new ForbiddenException("You do not have access to this notification");
        }
        if (!notification.isRead()) {
            notification.setRead(true);
            notification.setReadAt(Instant.now());
            notification = notificationRepository.save(notification);
        }
        return toResponse(notification);
    }

    @Transactional
    public void markAllAsRead(UUID userId) {
        notificationRepository.markAllReadForUser(userId, Instant.now());
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void notifyUser(
            User recipient,
            String type,
            String title,
            String message,
            String referenceType,
            UUID referenceId
    ) {
        notifyAndEmail(recipient, type, title, message, referenceType, referenceId);
    }

    private void notifyAndEmail(
            User recipient,
            String type,
            String title,
            String message,
            String referenceType,
            UUID referenceId
    ) {
        Notification notification = new Notification();
        notification.setUser(recipient);
        notification.setNotificationType(type);
        notification.setChannel(NotificationChannel.BOTH);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setReferenceType(referenceType);
        notification.setReferenceId(referenceId);
        notification.setRead(false);

        Notification saved = notificationRepository.save(notification);
        emailSender.sendEmailAsync(saved.getId(), recipient.getEmail(), title, message);
    }

    private NotificationResponse toResponse(Notification n) {
        return new NotificationResponse(
                n.getId(),
                n.getNotificationType(),
                n.getTitle(),
                n.getMessage(),
                n.getReferenceType(),
                n.getReferenceId(),
                n.isRead(),
                n.getReadAt(),
                n.getCreatedAt()
        );
    }
}
