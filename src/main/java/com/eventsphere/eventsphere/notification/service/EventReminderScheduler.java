package com.eventsphere.eventsphere.notification.service;

import com.eventsphere.eventsphere.booking.entity.Booking;
import com.eventsphere.eventsphere.booking.entity.BookingStatus;
import com.eventsphere.eventsphere.booking.repository.BookingRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Periodically dispatches 24-hour pre-event reminders to confirmed attendees.
 */
@Slf4j
@Component
public class EventReminderScheduler {

    private final BookingRepository bookingRepository;
    private final NotificationService notificationService;

    public EventReminderScheduler(BookingRepository bookingRepository, NotificationService notificationService) {
        this.bookingRepository = bookingRepository;
        this.notificationService = notificationService;
    }

    @Scheduled(fixedDelayString = "${app.notification.reminder-poll-ms:3600000}")
    public void dispatchUpcomingEventReminders() {
        Instant now = Instant.now();
        Instant horizon = now.plus(24, ChronoUnit.HOURS);
        List<Booking> bookings = bookingRepository.findBookingsForEventReminderWindow(
                BookingStatus.CONFIRMED, now, horizon
        );
        for (Booking booking : bookings) {
            try {
                notificationService.sendEventReminderIfNotSent(booking);
            } catch (Exception ex) {
                log.warn("Failed to dispatch reminder for booking {}: {}", booking.getId(), ex.getMessage());
            }
        }
    }
}
