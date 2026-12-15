package com.eventsphere.eventsphere.event.mapper;

import com.eventsphere.eventsphere.category.mapper.CategoryMapper;
import com.eventsphere.eventsphere.event.dto.EventDetailResponse;
import com.eventsphere.eventsphere.event.dto.EventSummaryResponse;
import com.eventsphere.eventsphere.event.entity.Event;
import com.eventsphere.eventsphere.venue.mapper.VenueMapper;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class EventMapper {

    private final CategoryMapper categoryMapper;
    private final VenueMapper venueMapper;

    public EventMapper(CategoryMapper categoryMapper, VenueMapper venueMapper) {
        this.categoryMapper = categoryMapper;
        this.venueMapper = venueMapper;
    }

    public EventSummaryResponse toSummary(
            Event event,
            String organizerDisplayName,
            BigDecimal minPrice,
            BigDecimal maxPrice
    ) {
        return new EventSummaryResponse(
                event.getId(),
                event.getTitle(),
                event.getSlug(),
                event.getCoverImageUrl(),
                event.getStartAt(),
                event.getEndAt(),
                event.getRegistrationDeadline(),
                event.getTimezone(),
                event.getStatus(),
                event.isFeatured(),
                event.isAdminApproved(),
                event.getTotalCapacity(),
                event.getCurrency(),
                minPrice,
                maxPrice,
                categoryMapper.toResponse(event.getCategory()),
                venueMapper.toResponse(event.getVenue()),
                event.getOrganizer().getId(),
                organizerDisplayName
        );
    }

    public EventDetailResponse toDetail(
            Event event,
            String organizerDisplayName,
            BigDecimal minPrice,
            BigDecimal maxPrice
    ) {
        return new EventDetailResponse(
                event.getId(),
                event.getTitle(),
                event.getSlug(),
                event.getDescription(),
                event.getCoverImageUrl(),
                event.getStartAt(),
                event.getEndAt(),
                event.getRegistrationDeadline(),
                event.getTimezone(),
                event.getStatus(),
                event.getRejectionReason(),
                event.isFeatured(),
                event.isAdminApproved(),
                event.getTotalCapacity(),
                event.getCurrency(),
                minPrice,
                maxPrice,
                categoryMapper.toResponse(event.getCategory()),
                venueMapper.toResponse(event.getVenue()),
                event.getOrganizer().getId(),
                organizerDisplayName,
                event.getPublishedAt(),
                event.getCreatedAt()
        );
    }
}
