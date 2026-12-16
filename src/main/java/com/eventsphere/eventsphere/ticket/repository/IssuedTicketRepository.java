package com.eventsphere.eventsphere.ticket.repository;

import com.eventsphere.eventsphere.ticket.entity.IssuedTicket;
import com.eventsphere.eventsphere.ticket.entity.IssuedTicketStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface IssuedTicketRepository extends JpaRepository<IssuedTicket, UUID> {

    Page<IssuedTicket> findByAttendeeIdOrderByIssuedAtDesc(UUID attendeeId, Pageable pageable);

    Page<IssuedTicket> findByEventIdOrderByIssuedAtDesc(UUID eventId, Pageable pageable);

    List<IssuedTicket> findByEventIdOrderByIssuedAtAsc(UUID eventId);

    List<IssuedTicket> findByBookingId(UUID bookingId);

    Optional<IssuedTicket> findByQrTokenHash(String qrTokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from IssuedTicket t where t.qrTokenHash = :qrTokenHash")
    Optional<IssuedTicket> findByQrTokenHashForUpdate(String qrTokenHash);

    long countByEventIdAndStatus(UUID eventId, IssuedTicketStatus status);

    long countByEventId(UUID eventId);

    @Query("select count(t) from IssuedTicket t where t.event.organizer.id = :organizerId and t.status in :statuses")
    long countByOrganizerIdAndStatusIn(UUID organizerId, List<IssuedTicketStatus> statuses);

    @Query("select t.event.id, " +
           "sum(case when t.status in ('VALID', 'USED') then 1 else 0 end), " +
           "sum(case when t.status = 'USED' then 1 else 0 end) " +
           "from IssuedTicket t where t.event.organizer.id = :organizerId group by t.event.id")
    List<Object[]> countOrganizerTicketStatsByEvent(UUID organizerId);
}
