package com.eventsphere.eventsphere.booking.service;

import com.eventsphere.eventsphere.booking.entity.Booking;
import com.eventsphere.eventsphere.booking.entity.BookingStatus;
import com.eventsphere.eventsphere.booking.repository.BookingRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

/**
 * Periodically expires overdue PENDING bookings and releases reserved ticket inventory.
 */
@Slf4j
@Component
public class BookingExpirationScheduler {

    private static final int BATCH_SIZE = 100;

    private final BookingRepository bookingRepository;
    private final BookingService bookingService;

    public BookingExpirationScheduler(BookingRepository bookingRepository, BookingService bookingService) {
        this.bookingRepository = bookingRepository;
        this.bookingService = bookingService;
    }

    @Scheduled(fixedDelayString = "${app.booking.expiration-poll-ms:30000}")
    public void expirePendingBookings() {
        Instant now = Instant.now();
        List<Booking> expiredCandidates = bookingRepository.findExpiredPendingBookings(
                BookingStatus.PENDING,
                now,
                PageRequest.of(0, BATCH_SIZE)
        );
        int expiredCount = 0;
        for (Booking candidate : expiredCandidates) {
            try {
                if (bookingService.expireBookingIfPending(candidate.getId(), now)) {
                    expiredCount++;
                }
            } catch (Exception ex) {
                log.warn("Failed to expire pending booking {}: {}", candidate.getId(), ex.getMessage());
            }
        }
        if (expiredCount > 0) {
            log.info("Expired {} overdue pending bookings and restored ticket inventory", expiredCount);
        }
    }
}
