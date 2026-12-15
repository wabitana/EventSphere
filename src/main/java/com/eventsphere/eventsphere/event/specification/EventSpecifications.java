package com.eventsphere.eventsphere.event.specification;

import com.eventsphere.eventsphere.event.dto.EventFilterRequest;
import com.eventsphere.eventsphere.event.entity.Event;
import com.eventsphere.eventsphere.event.entity.EventStatus;
import com.eventsphere.eventsphere.ticket.entity.TicketType;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Dynamic JPA Criteria specifications for public event discovery, search, and filtering.
 */
public final class EventSpecifications {

    private EventSpecifications() {
    }

    public static Specification<Event> publishedWithFilters(EventFilterRequest filter) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("status"), EventStatus.PUBLISHED));

            if (filter == null) {
                return cb.and(predicates.toArray(Predicate[]::new));
            }

            if (filter.q() != null && !filter.q().isBlank()) {
                String pattern = "%" + filter.q().trim().toLowerCase(Locale.ROOT) + "%";
                var venueJoin = root.join("venue", JoinType.INNER);
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("title")), pattern),
                        cb.like(cb.lower(root.get("description")), pattern),
                        cb.like(cb.lower(venueJoin.get("name")), pattern),
                        cb.like(cb.lower(venueJoin.get("city")), pattern)
                ));
            }

            if (filter.categoryId() != null) {
                predicates.add(cb.equal(root.get("category").get("id"), filter.categoryId()));
            }

            if (filter.categorySlug() != null && !filter.categorySlug().isBlank()) {
                predicates.add(cb.equal(
                        cb.lower(root.get("category").get("slug")),
                        filter.categorySlug().trim().toLowerCase(Locale.ROOT)
                ));
            }

            if (filter.city() != null && !filter.city().isBlank()) {
                predicates.add(cb.equal(
                        cb.lower(root.get("venue").get("city")),
                        filter.city().trim().toLowerCase(Locale.ROOT)
                ));
            }

            if (filter.country() != null && !filter.country().isBlank()) {
                predicates.add(cb.equal(
                        cb.lower(root.get("venue").get("country")),
                        filter.country().trim().toLowerCase(Locale.ROOT)
                ));
            }

            if (filter.startFrom() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("startAt"), filter.startFrom()));
            }

            if (filter.startTo() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("startAt"), filter.startTo()));
            }

            if (filter.featured() != null) {
                predicates.add(cb.equal(root.get("featured"), filter.featured()));
            }

            if (filter.minPrice() != null || filter.maxPrice() != null) {
                Subquery<TicketType> ticketSubquery = query.subquery(TicketType.class);
                Root<TicketType> ticketRoot = ticketSubquery.from(TicketType.class);
                List<Predicate> subPredicates = new ArrayList<>();
                subPredicates.add(cb.equal(ticketRoot.get("event").get("id"), root.get("id")));
                subPredicates.add(cb.isTrue(ticketRoot.get("active")));

                BigDecimal minPrice = filter.minPrice();
                BigDecimal maxPrice = filter.maxPrice();
                if (minPrice != null) {
                    subPredicates.add(cb.greaterThanOrEqualTo(ticketRoot.get("price"), minPrice));
                }
                if (maxPrice != null) {
                    subPredicates.add(cb.lessThanOrEqualTo(ticketRoot.get("price"), maxPrice));
                }

                ticketSubquery.select(ticketRoot).where(subPredicates.toArray(Predicate[]::new));
                predicates.add(cb.exists(ticketSubquery));
            }

            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}
