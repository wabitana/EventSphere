package com.eventsphere.eventsphere.notification.service;

import com.eventsphere.eventsphere.booking.entity.Booking;
import com.eventsphere.eventsphere.booking.event.BookingConfirmedEvent;
import com.eventsphere.eventsphere.booking.repository.BookingRepository;
import com.eventsphere.eventsphere.common.exception.ForbiddenException;
import com.eventsphere.eventsphere.event.entity.Event;
import com.eventsphere.eventsphere.notification.dto.NotificationResponse;
import com.eventsphere.eventsphere.notification.entity.Notification;
import com.eventsphere.eventsphere.notification.repository.NotificationRepository;
import com.eventsphere.eventsphere.user.entity.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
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
class NotificationServiceTest {

    @Mock
    private NotificationRepository notificationRepository;
    @Mock
    private BookingRepository bookingRepository;
    @Mock
    private NotificationEmailSender emailSender;

    private NotificationService notificationService;
    private User attendee;
    private User organizer;
    private Event event;
    private Booking booking;

    @BeforeEach
    void setUp() {
        notificationService = new NotificationService(notificationRepository, bookingRepository, emailSender);

        attendee = new User();
        attendee.setId(UUID.randomUUID());
        attendee.setEmail("att@test.com");

        organizer = new User();
        organizer.setId(UUID.randomUUID());
        organizer.setEmail("org@test.com");

        event = new Event();
        event.setId(UUID.randomUUID());
        event.setTitle("Addis Summit");
        event.setOrganizer(organizer);
        event.setStartAt(Instant.now().plusSeconds(7200));
        event.setTimezone("Africa/Addis_Ababa");

        booking = new Booking();
        booking.setId(UUID.randomUUID());
        booking.setBookingReference("ES-123");
        booking.setAttendee(attendee);
        booking.setEvent(event);
        booking.setGrossAmount(new BigDecimal("500.00"));
        booking.setCurrency("ETB");
    }

    @Test
    void bookingConfirmedNotifiesAttendeeAndOrganizerAndEmailsAsync() {
        when(bookingRepository.findById(booking.getId())).thenReturn(Optional.of(booking));
        when(notificationRepository.save(any(Notification.class))).thenAnswer(inv -> {
            Notification n = inv.getArgument(0);
            n.setId(UUID.randomUUID());
            return n;
        });

        notificationService.onBookingConfirmed(new BookingConfirmedEvent(booking.getId(), event.getId(), attendee.getId()));

        verify(notificationRepository, times(2)).save(any(Notification.class));
        verify(emailSender, times(2)).sendEmailAsync(any(), any(), any(), any());
    }

    @Test
    void deduplicatesEventRemindersAndEnforcesReadOwnership() {
        when(notificationRepository.existsByUserIdAndNotificationTypeAndReferenceId(
                attendee.getId(), "EVENT_REMINDER", event.getId()
        )).thenReturn(true);

        notificationService.sendEventReminderIfNotSent(booking);
        verify(notificationRepository, never()).save(any());

        Notification owned = new Notification();
        owned.setId(UUID.randomUUID());
        owned.setUser(attendee);
        owned.setNotificationType("BOOKING_CONFIRMED");
        owned.setTitle("Confirmed");
        owned.setMessage("Done");

        when(notificationRepository.findById(owned.getId())).thenReturn(Optional.of(owned));
        assertThatThrownBy(() -> notificationService.markAsRead(organizer.getId(), owned.getId()))
                .isInstanceOf(ForbiddenException.class);

        when(notificationRepository.save(any(Notification.class))).thenAnswer(inv -> inv.getArgument(0));
        NotificationResponse read = notificationService.markAsRead(attendee.getId(), owned.getId());
        assertThat(read.read()).isTrue();
    }
}
