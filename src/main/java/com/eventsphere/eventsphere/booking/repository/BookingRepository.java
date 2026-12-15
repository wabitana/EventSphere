package com.eventsphere.eventsphere.booking.repository;

import com.eventsphere.eventsphere.booking.entity.Booking;
import com.eventsphere.eventsphere.booking.entity.BookingStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BookingRepository extends JpaRepository<Booking, UUID> {

    Optional<Booking> findByBookingReference(String bookingReference);

    Optional<Booking> findByAttendeeIdAndIdempotencyKey(UUID attendeeId, String idempotencyKey);

    Page<Booking> findByAttendeeIdOrderByCreatedAtDesc(UUID attendeeId, Pageable pageable);

    Page<Booking> findByEventIdOrderByCreatedAtDesc(UUID eventId, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Booking b where b.id = :id")
    Optional<Booking> findByIdForUpdate(UUID id);

    @Query("select b from Booking b where b.status = :status and b.expiresAt < :now")
    List<Booking> findExpiredPendingBookings(BookingStatus status, Instant now, Pageable pageable);

    boolean existsByAttendeeIdAndEventIdAndStatus(UUID attendeeId, UUID eventId, BookingStatus status);

    @Query("select count(b) from Booking b where b.event.organizer.id = :organizerId and b.status = :status")
    long countByOrganizerIdAndStatus(UUID organizerId, BookingStatus status);

    @Query("select coalesce(sum(b.grossAmount), 0), coalesce(sum(b.platformFeeAmount), 0), coalesce(sum(b.netAmount), 0) " +
           "from Booking b where b.event.organizer.id = :organizerId and b.status = :status")
    Object[] sumOrganizerFinancialsByStatus(UUID organizerId, BookingStatus status);

    @Query("select b.event.id, coalesce(sum(b.grossAmount), 0), coalesce(sum(b.netAmount), 0) " +
           "from Booking b where b.event.organizer.id = :organizerId and b.status = :status group by b.event.id")
    List<Object[]> sumOrganizerEventFinancials(UUID organizerId, BookingStatus status);

    @Query("select b from Booking b join fetch b.event e join fetch b.attendee a " +
           "where b.status = :status and e.startAt between :windowStart and :windowEnd")
    List<Booking> findBookingsForEventReminderWindow(BookingStatus status, Instant windowStart, Instant windowEnd);
}
