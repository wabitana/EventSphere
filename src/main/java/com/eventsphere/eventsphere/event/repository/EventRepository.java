package com.eventsphere.eventsphere.event.repository;

import com.eventsphere.eventsphere.event.entity.Event;
import com.eventsphere.eventsphere.event.entity.EventStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EventRepository extends JpaRepository<Event, UUID>, JpaSpecificationExecutor<Event> {

    Optional<Event> findBySlug(String slug);

    boolean existsBySlug(String slug);

    Page<Event> findByOrganizerId(UUID organizerId, Pageable pageable);

    List<Event> findByOrganizerId(UUID organizerId);

    Page<Event> findByStatus(EventStatus status, Pageable pageable);

    Page<Event> findByStatusAndFeaturedTrue(EventStatus status, Pageable pageable);

    long countByOrganizerIdAndStatus(UUID organizerId, EventStatus status);

    long countByOrganizerId(UUID organizerId);

    long countByStatus(EventStatus status);

    boolean existsByCategoryId(UUID categoryId);

    @Query("select c.id, c.name, count(distinct e.id), coalesce(sum(tt.totalQuantity - tt.availableQuantity), 0) " +
           "from Event e join e.category c left join TicketType tt on tt.event.id = e.id " +
           "where e.status = 'PUBLISHED' group by c.id, c.name order by count(distinct e.id) desc")
    List<Object[]> findPopularCategoriesMetrics();

    @Modifying(clearAutomatically = true)
    @Query("UPDATE Event e SET e.viewsCount = e.viewsCount + 1 WHERE e.id = :eventId")
    int incrementViewsCount(@Param("eventId") UUID eventId);
}
