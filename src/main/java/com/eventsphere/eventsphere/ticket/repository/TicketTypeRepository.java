package com.eventsphere.eventsphere.ticket.repository;

import com.eventsphere.eventsphere.ticket.entity.TicketType;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TicketTypeRepository extends JpaRepository<TicketType, UUID> {

    List<TicketType> findByEventIdOrderByPriceAsc(UUID eventId);

    List<TicketType> findByEventIdAndActiveTrueOrderByPriceAsc(UUID eventId);

    Optional<TicketType> findByIdAndEventId(UUID id, UUID eventId);

    boolean existsByEventIdAndNameIgnoreCase(UUID eventId, String name);

    @Query("select coalesce(sum(tt.totalQuantity), 0) from TicketType tt where tt.event.id = :eventId")
    int sumTotalQuantityByEventId(UUID eventId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select tt from TicketType tt where tt.id = :id and tt.event.id = :eventId")
    Optional<TicketType> findByIdAndEventIdForUpdate(UUID id, UUID eventId);

    @Query("select tt.event.id, min(tt.price), max(tt.price) from TicketType tt " +
           "where tt.event.id in :eventIds and tt.active = true group by tt.event.id")
    List<Object[]> findActivePriceBoundsByEventIds(Collection<UUID> eventIds);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select tt from TicketType tt where tt.id in :ids order by tt.id asc")
    List<TicketType> findAllByIdInForUpdate(Collection<UUID> ids);

    @Query("select tt.name, tt.event.title, (tt.totalQuantity - tt.availableQuantity), tt.totalQuantity, " +
           "(tt.price * (tt.totalQuantity - tt.availableQuantity)) " +
           "from TicketType tt where tt.event.organizer.id = :organizerId order by (tt.totalQuantity - tt.availableQuantity) desc")
    List<Object[]> findOrganizerTicketTierPerformance(UUID organizerId);
}
