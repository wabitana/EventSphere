package com.eventsphere.eventsphere.event.controller;

import com.eventsphere.eventsphere.auth.security.JwtAuthenticationFilter;
import com.eventsphere.eventsphere.auth.security.RestAccessDeniedHandler;
import com.eventsphere.eventsphere.auth.security.RestAuthenticationEntryPoint;
import com.eventsphere.eventsphere.auth.service.JwtService;
import com.eventsphere.eventsphere.category.controller.AdminCategoryController;
import com.eventsphere.eventsphere.category.controller.CategoryController;
import com.eventsphere.eventsphere.category.service.CategoryService;
import com.eventsphere.eventsphere.common.dto.PagedResponse;
import com.eventsphere.eventsphere.common.exception.GlobalExceptionHandler;
import com.eventsphere.eventsphere.config.SecurityConfig;
import com.eventsphere.eventsphere.event.dto.EventDetailResponse;
import com.eventsphere.eventsphere.event.entity.EventStatus;
import com.eventsphere.eventsphere.event.service.EventService;
import com.eventsphere.eventsphere.user.entity.User;
import com.eventsphere.eventsphere.user.entity.UserRole;
import com.eventsphere.eventsphere.user.entity.UserStatus;
import com.eventsphere.eventsphere.user.repository.UserRepository;
import com.eventsphere.eventsphere.venue.controller.VenueController;
import com.eventsphere.eventsphere.venue.service.VenueService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({
        PublicEventController.class,
        OrganizerEventController.class,
        AdminEventController.class,
        CategoryController.class,
        AdminCategoryController.class,
        VenueController.class
})
@Import({
        SecurityConfig.class,
        JwtService.class,
        JwtAuthenticationFilter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
@ActiveProfiles("test")
class EventAndVenueSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private EventService eventService;

    @MockitoBean
    private CategoryService categoryService;

    @MockitoBean
    private VenueService venueService;

    @MockitoBean
    private UserRepository userRepository;

    private User attendee;
    private User organizer;
    private User admin;

    @BeforeEach
    void setUp() {
        attendee = user(UserRole.ATTENDEE, "att@test.com");
        organizer = user(UserRole.ORGANIZER, "org@test.com");
        admin = user(UserRole.SUPER_ADMIN, "admin@test.com");
    }

    @Test
    void publicDiscoveryEndpointsAreAccessibleWithoutAuth() throws Exception {
        when(eventService.listPublicEvents(any(), any())).thenReturn(new PagedResponse<>(List.of(), 0, 12, 0, 0, true));
        when(categoryService.listActiveCategories()).thenReturn(List.of());
        when(venueService.listVenues(any(), any())).thenReturn(new PagedResponse<>(List.of(), 0, 20, 0, 0, true));

        mockMvc.perform(get("/api/v1/events")).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/categories")).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/venues")).andExpect(status().isOk());
    }

    @Test
    void attendeeCannotCreateEventsOrApproveEvents() throws Exception {
        String attendeeJwt = jwtService.generateAccessToken(attendee);
        when(userRepository.findById(attendee.getId())).thenReturn(Optional.of(attendee));

        mockMvc.perform(post("/api/v1/organizer/events")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + attendeeJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validEventPayload()))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/admin/events/" + UUID.randomUUID() + "/approve")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + attendeeJwt))
                .andExpect(status().isForbidden());
    }

    @Test
    void organizerCanCreateEventButCannotAccessAdminModeration() throws Exception {
        String organizerJwt = jwtService.generateAccessToken(organizer);
        when(userRepository.findById(organizer.getId())).thenReturn(Optional.of(organizer));
        when(eventService.createEvent(eq(organizer.getId()), any())).thenReturn(sampleDetail(EventStatus.DRAFT));

        mockMvc.perform(post("/api/v1/organizer/events")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validEventPayload()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("DRAFT"));

        mockMvc.perform(post("/api/v1/admin/categories")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"Hackathons\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void superAdminCanApproveSubmittedEvent() throws Exception {
        String adminJwt = jwtService.generateAccessToken(admin);
        UUID eventId = UUID.randomUUID();
        when(userRepository.findById(admin.getId())).thenReturn(Optional.of(admin));
        when(eventService.approveEvent(eq(admin.getId()), eq(eventId), anyBoolean()))
                .thenReturn(sampleDetail(EventStatus.PUBLISHED));

        mockMvc.perform(post("/api/v1/admin/events/" + eventId + "/approve")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PUBLISHED"));
    }

    private User user(UserRole role, String email) {
        User u = new User();
        u.setId(UUID.randomUUID());
        u.setEmail(email);
        u.setFullName("Test " + role.name());
        u.setPasswordHash("hash");
        u.setRole(role);
        u.setStatus(UserStatus.ACTIVE);
        u.setEmailVerified(true);
        return u;
    }

    private String validEventPayload() {
        Instant start = Instant.now().plus(10, ChronoUnit.DAYS);
        return """
                {
                  "title": "Addis Cloud Conference",
                  "description": "Production engineering and cloud architecture summit.",
                  "categoryId": "%s",
                  "venueId": "%s",
                  "startAt": "%s",
                  "endAt": "%s",
                  "registrationDeadline": "%s",
                  "timezone": "Africa/Addis_Ababa",
                  "totalCapacity": 200,
                  "currency": "ETB"
                }
                """.formatted(
                UUID.randomUUID(),
                UUID.randomUUID(),
                start,
                start.plus(6, ChronoUnit.HOURS),
                start.minus(1, ChronoUnit.DAYS)
        );
    }

    private EventDetailResponse sampleDetail(EventStatus status) {
        Instant now = Instant.now();
        return new EventDetailResponse(
                UUID.randomUUID(),
                "Addis Cloud Conference",
                "addis-cloud-conference",
                "Production engineering and cloud architecture summit.",
                null,
                now.plus(10, ChronoUnit.DAYS),
                now.plus(11, ChronoUnit.DAYS),
                now.plus(9, ChronoUnit.DAYS),
                "Africa/Addis_Ababa",
                status,
                null,
                false,
                status == EventStatus.PUBLISHED,
                200,
                "ETB",
                null,
                null,
                null,
                null,
                organizer.getId(),
                "Org",
                status == EventStatus.PUBLISHED ? now : null,
                now
        );
    }
}
