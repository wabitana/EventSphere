package com.eventsphere.eventsphere.venue.service;

import com.eventsphere.eventsphere.common.exception.BadRequestException;
import com.eventsphere.eventsphere.common.exception.ForbiddenException;
import com.eventsphere.eventsphere.user.entity.User;
import com.eventsphere.eventsphere.user.entity.UserRole;
import com.eventsphere.eventsphere.user.repository.UserRepository;
import com.eventsphere.eventsphere.venue.dto.CreateVenueRequest;
import com.eventsphere.eventsphere.venue.dto.UpdateVenueRequest;
import com.eventsphere.eventsphere.venue.dto.VenueResponse;
import com.eventsphere.eventsphere.venue.entity.Venue;
import com.eventsphere.eventsphere.venue.mapper.VenueMapper;
import com.eventsphere.eventsphere.venue.repository.VenueRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VenueServiceTest {

    @Mock
    private VenueRepository venueRepository;
    @Mock
    private UserRepository userRepository;

    private VenueService venueService;

    @BeforeEach
    void setUp() {
        venueService = new VenueService(venueRepository, userRepository, new VenueMapper());
    }

    @Test
    void rejectsInvalidTimezoneOnCreate() {
        UUID creatorId = UUID.randomUUID();
        CreateVenueRequest req = new CreateVenueRequest(
                "Hall A", "Bole Rd", "Addis Ababa", "Ethiopia", null, null, null, 200, "Mars/Olympus"
        );

        assertThatThrownBy(() -> venueService.createVenue(creatorId, req))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void enforcesOwnershipOnUpdateExceptSuperAdmin() {
        UUID ownerId = UUID.randomUUID();
        UUID otherId = UUID.randomUUID();
        UUID venueId = UUID.randomUUID();

        User owner = new User();
        owner.setId(ownerId);

        Venue venue = new Venue();
        venue.setId(venueId);
        venue.setCreatedBy(owner);

        UpdateVenueRequest update = new UpdateVenueRequest(
                "Updated Hall", "Bole", "Addis Ababa", "Ethiopia", null, null, null, 300, "Africa/Addis_Ababa"
        );

        when(venueRepository.findById(venueId)).thenReturn(Optional.of(venue));
        when(venueRepository.save(any(Venue.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThatThrownBy(() -> venueService.updateVenue(otherId, UserRole.ORGANIZER, venueId, update))
                .isInstanceOf(ForbiddenException.class);

        VenueResponse adminUpdated = venueService.updateVenue(otherId, UserRole.SUPER_ADMIN, venueId, update);
        assertThat(adminUpdated.name()).isEqualTo("Updated Hall");
        assertThat(adminUpdated.timezone()).isEqualTo("Africa/Addis_Ababa");
    }
}
