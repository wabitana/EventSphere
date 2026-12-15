package com.eventsphere.eventsphere.venue.service;

import com.eventsphere.eventsphere.common.dto.PagedResponse;
import com.eventsphere.eventsphere.common.exception.BadRequestException;
import com.eventsphere.eventsphere.common.exception.ForbiddenException;
import com.eventsphere.eventsphere.common.exception.ResourceNotFoundException;
import com.eventsphere.eventsphere.user.entity.User;
import com.eventsphere.eventsphere.user.entity.UserRole;
import com.eventsphere.eventsphere.user.repository.UserRepository;
import com.eventsphere.eventsphere.venue.dto.CreateVenueRequest;
import com.eventsphere.eventsphere.venue.dto.UpdateVenueRequest;
import com.eventsphere.eventsphere.venue.dto.VenueResponse;
import com.eventsphere.eventsphere.venue.entity.Venue;
import com.eventsphere.eventsphere.venue.mapper.VenueMapper;
import com.eventsphere.eventsphere.venue.repository.VenueRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.UUID;

@Service
public class VenueService {

    private final VenueRepository venueRepository;
    private final UserRepository userRepository;
    private final VenueMapper venueMapper;

    public VenueService(VenueRepository venueRepository, UserRepository userRepository, VenueMapper venueMapper) {
        this.venueRepository = venueRepository;
        this.userRepository = userRepository;
        this.venueMapper = venueMapper;
    }

    @Transactional(readOnly = true)
    public PagedResponse<VenueResponse> listVenues(String city, Pageable pageable) {
        Page<Venue> page = (city == null || city.isBlank())
                ? venueRepository.findAll(pageable)
                : venueRepository.findByCityIgnoreCase(city.trim(), pageable);
        return PagedResponse.from(page.map(venueMapper::toResponse));
    }

    @Transactional(readOnly = true)
    public VenueResponse getVenue(UUID id) {
        return venueMapper.toResponse(findVenue(id));
    }

    @Transactional
    public VenueResponse createVenue(UUID creatorId, CreateVenueRequest request) {
        String validTimezone = validateTimezone(request.timezone());
        User creator = userRepository.findById(creatorId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Venue venue = new Venue();
        applyFields(venue, request.name(), request.addressLine(), request.city(), request.country(),
                request.postalCode(), request.latitude(), request.longitude(), request.capacity(), validTimezone);
        venue.setCreatedBy(creator);

        return venueMapper.toResponse(venueRepository.save(venue));
    }

    @Transactional
    public VenueResponse updateVenue(UUID actorId, UserRole actorRole, UUID venueId, UpdateVenueRequest request) {
        Venue venue = findVenue(venueId);
        if (actorRole != UserRole.SUPER_ADMIN
                && (venue.getCreatedBy() == null || !venue.getCreatedBy().getId().equals(actorId))) {
            throw new ForbiddenException("You do not have permission to update this venue");
        }

        String validTimezone = validateTimezone(request.timezone());
        applyFields(venue, request.name(), request.addressLine(), request.city(), request.country(),
                request.postalCode(), request.latitude(), request.longitude(), request.capacity(), validTimezone);

        return venueMapper.toResponse(venueRepository.save(venue));
    }

    public Venue findVenue(UUID id) {
        return venueRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Venue not found"));
    }

    private void applyFields(
            Venue venue,
            String name,
            String addressLine,
            String city,
            String country,
            String postalCode,
            java.math.BigDecimal latitude,
            java.math.BigDecimal longitude,
            int capacity,
            String timezone
    ) {
        venue.setName(name.trim());
        venue.setAddressLine(addressLine.trim());
        venue.setCity(city.trim());
        venue.setCountry(country.trim());
        venue.setPostalCode(trimToNull(postalCode));
        venue.setLatitude(latitude);
        venue.setLongitude(longitude);
        venue.setCapacity(capacity);
        venue.setTimezone(timezone);
    }

    private String validateTimezone(String timezone) {
        String trimmed = timezone.trim();
        try {
            return ZoneId.of(trimmed).getId();
        } catch (DateTimeException ex) {
            throw new BadRequestException("Invalid IANA timezone: " + trimmed);
        }
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
