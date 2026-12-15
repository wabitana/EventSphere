package com.eventsphere.eventsphere.venue.mapper;

import com.eventsphere.eventsphere.venue.dto.VenueResponse;
import com.eventsphere.eventsphere.venue.entity.Venue;
import org.springframework.stereotype.Component;

@Component
public class VenueMapper {

    public VenueResponse toResponse(Venue venue) {
        return new VenueResponse(
                venue.getId(),
                venue.getName(),
                venue.getAddressLine(),
                venue.getCity(),
                venue.getCountry(),
                venue.getPostalCode(),
                venue.getLatitude(),
                venue.getLongitude(),
                venue.getCapacity(),
                venue.getTimezone(),
                venue.getCreatedBy() != null ? venue.getCreatedBy().getId() : null
        );
    }
}
