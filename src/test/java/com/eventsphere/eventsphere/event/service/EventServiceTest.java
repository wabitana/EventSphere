package com.eventsphere.eventsphere.event.service;

import com.eventsphere.eventsphere.category.entity.Category;
import com.eventsphere.eventsphere.category.mapper.CategoryMapper;
import com.eventsphere.eventsphere.category.service.CategoryService;
import com.eventsphere.eventsphere.common.exception.BadRequestException;
import com.eventsphere.eventsphere.common.exception.ConflictException;
import com.eventsphere.eventsphere.common.exception.ForbiddenException;
import com.eventsphere.eventsphere.common.exception.ResourceNotFoundException;
import com.eventsphere.eventsphere.event.dto.CreateEventRequest;
import com.eventsphere.eventsphere.event.dto.EventDetailResponse;
import com.eventsphere.eventsphere.event.entity.Event;
import com.eventsphere.eventsphere.event.entity.EventStatus;
import com.eventsphere.eventsphere.event.mapper.EventMapper;
import com.eventsphere.eventsphere.event.repository.EventRepository;
import com.eventsphere.eventsphere.ticket.repository.TicketTypeRepository;
import com.eventsphere.eventsphere.user.entity.OrganizerApprovalStatus;
import com.eventsphere.eventsphere.user.entity.OrganizerProfile;
import com.eventsphere.eventsphere.user.entity.User;
import com.eventsphere.eventsphere.user.entity.UserRole;
import com.eventsphere.eventsphere.user.repository.OrganizerProfileRepository;
import com.eventsphere.eventsphere.user.repository.UserRepository;
import com.eventsphere.eventsphere.venue.entity.Venue;
import com.eventsphere.eventsphere.venue.mapper.VenueMapper;
import com.eventsphere.eventsphere.venue.service.VenueService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EventServiceTest {

    @Mock
    private EventRepository eventRepository;
    @Mock
    private CategoryService categoryService;
    @Mock
    private VenueService venueService;
    @Mock
    private UserRepository userRepository;
    @Mock
    private OrganizerProfileRepository organizerProfileRepository;
    @Mock
    private TicketTypeRepository ticketTypeRepository;

    private EventService eventService;

    private User organizer;
    private User otherOrganizer;
    private User admin;
    private Category category;
    private Venue venue;

    @BeforeEach
    void setUp() {
        eventService = new EventService(
                eventRepository,
                categoryService,
                venueService,
                userRepository,
                organizerProfileRepository,
                ticketTypeRepository,
                new EventMapper(new CategoryMapper(), new VenueMapper())
        );

        organizer = new User();
        organizer.setId(UUID.randomUUID());
        organizer.setFullName("Organizer One");
        organizer.setRole(UserRole.ORGANIZER);

        otherOrganizer = new User();
        otherOrganizer.setId(UUID.randomUUID());
        otherOrganizer.setFullName("Organizer Two");
        otherOrganizer.setRole(UserRole.ORGANIZER);

        admin = new User();
        admin.setId(UUID.randomUUID());
        admin.setFullName("Super Admin");
        admin.setRole(UserRole.SUPER_ADMIN);

        category = new Category();
        category.setId(UUID.randomUUID());
        category.setName("Tech");
        category.setSlug("tech");
        category.setActive(true);

        venue = new Venue();
        venue.setId(UUID.randomUUID());
        venue.setName("Millennium Hall");
        venue.setAddressLine("Bole");
        venue.setCity("Addis Ababa");
        venue.setCountry("Ethiopia");
        venue.setCapacity(500);
        venue.setTimezone("Africa/Addis_Ababa");
    }

    @Test
    void unapprovedOrganizerCannotCreateEvent() {
        OrganizerProfile pendingProfile = new OrganizerProfile();
        pendingProfile.setUser(organizer);
        pendingProfile.setOrganizationName("Pending Org");
        pendingProfile.setApprovalStatus(OrganizerApprovalStatus.PENDING);

        when(userRepository.findById(organizer.getId())).thenReturn(Optional.of(organizer));
        when(organizerProfileRepository.findByUserId(organizer.getId())).thenReturn(Optional.of(pendingProfile));

        assertThatThrownBy(() -> eventService.createEvent(organizer.getId(), validCreateRequest(100)))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void enforcesCapacityAgainstVenueAndScheduleOrder() {
        when(userRepository.findById(organizer.getId())).thenReturn(Optional.of(organizer));
        mockApprovedOrganizer(organizer);
        when(categoryService.findCategory(category.getId())).thenReturn(category);
        when(venueService.findVenue(venue.getId())).thenReturn(venue);

        assertThatThrownBy(() -> eventService.createEvent(organizer.getId(), validCreateRequest(600)))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void enforcesOwnershipAndApprovalBeforePublish() {
        Event event = new Event();
        event.setId(UUID.randomUUID());
        event.setOrganizer(organizer);
        event.setCategory(category);
        event.setVenue(venue);
        event.setTitle("Addis Tech Summit");
        event.setSlug("addis-tech-summit");
        event.setDescription("Annual conference");
        event.setStartAt(Instant.now().plus(10, ChronoUnit.DAYS));
        event.setEndAt(Instant.now().plus(11, ChronoUnit.DAYS));
        event.setRegistrationDeadline(Instant.now().plus(9, ChronoUnit.DAYS));
        event.setTimezone("Africa/Addis_Ababa");
        event.setTotalCapacity(200);
        event.setStatus(EventStatus.DRAFT);

        mockApprovedOrganizer(organizer);
        when(eventRepository.findById(event.getId())).thenReturn(Optional.of(event));
        when(eventRepository.save(any(Event.class))).thenAnswer(inv -> inv.getArgument(0));
        when(ticketTypeRepository.findActivePriceBoundsByEventIds(List.of(event.getId()))).thenReturn(List.of());

        // Non-owner cannot view or submit
        assertThatThrownBy(() -> eventService.getOrganizerEvent(otherOrganizer.getId(), event.getId()))
                .isInstanceOf(ForbiddenException.class);

        // Public endpoint hides DRAFT event
        assertThatThrownBy(() -> eventService.getPublicEventById(event.getId()))
                .isInstanceOf(ResourceNotFoundException.class);

        // Submit -> PENDING_APPROVAL; organizer cannot publish before admin approval
        EventDetailResponse submitted = eventService.submitForApproval(organizer.getId(), event.getId());
        assertThat(submitted.status()).isEqualTo(EventStatus.PENDING_APPROVAL);

        assertThatThrownBy(() -> eventService.publishApprovedEvent(organizer.getId(), event.getId()))
                .isInstanceOf(ForbiddenException.class);

        // Cannot delete non-draft event
        assertThatThrownBy(() -> eventService.deleteDraftEvent(organizer.getId(), event.getId()))
                .isInstanceOf(ConflictException.class);

        // Admin approves without immediate publish, then organizer publishes
        when(userRepository.findById(admin.getId())).thenReturn(Optional.of(admin));
        EventDetailResponse approved = eventService.approveEvent(admin.getId(), event.getId(), false);
        assertThat(approved.adminApproved()).isTrue();
        assertThat(approved.status()).isEqualTo(EventStatus.PENDING_APPROVAL);

        EventDetailResponse published = eventService.publishApprovedEvent(organizer.getId(), event.getId());
        assertThat(published.status()).isEqualTo(EventStatus.PUBLISHED);
        assertThat(published.publishedAt()).isNotNull();
    }

    private void mockApprovedOrganizer(User orgUser) {
        OrganizerProfile approved = new OrganizerProfile();
        approved.setUser(orgUser);
        approved.setOrganizationName("Addis Tech Org");
        approved.setApprovalStatus(OrganizerApprovalStatus.APPROVED);

        when(organizerProfileRepository.findByUserId(orgUser.getId())).thenReturn(Optional.of(approved));
    }

    private CreateEventRequest validCreateRequest(int capacity) {
        Instant start = Instant.now().plus(10, ChronoUnit.DAYS);
        return new CreateEventRequest(
                "Addis Tech Summit",
                "Full day technology and startups conference in Addis Ababa.",
                null,
                category.getId(),
                venue.getId(),
                start,
                start.plus(8, ChronoUnit.HOURS),
                start.minus(1, ChronoUnit.DAYS),
                "Africa/Addis_Ababa",
                capacity,
                "ETB"
        );
    }
}
