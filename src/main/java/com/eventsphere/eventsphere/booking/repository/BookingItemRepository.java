package com.eventsphere.eventsphere.booking.repository;

import com.eventsphere.eventsphere.booking.entity.BookingItem;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface BookingItemRepository extends JpaRepository<BookingItem, UUID> {

    List<BookingItem> findByBookingId(UUID bookingId);

    boolean existsByTicketTypeId(UUID ticketTypeId);
}
