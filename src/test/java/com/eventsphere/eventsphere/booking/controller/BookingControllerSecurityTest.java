package com.eventsphere.eventsphere.booking.controller;

import com.eventsphere.eventsphere.auth.security.JwtAuthenticationFilter;
import com.eventsphere.eventsphere.auth.security.RestAccessDeniedHandler;
import com.eventsphere.eventsphere.auth.security.RestAuthenticationEntryPoint;
import com.eventsphere.eventsphere.auth.service.JwtService;
import com.eventsphere.eventsphere.booking.dto.BookingDetailResponse;
import com.eventsphere.eventsphere.booking.entity.BookingStatus;
import com.eventsphere.eventsphere.booking.service.BookingService;
import com.eventsphere.eventsphere.common.dto.PagedResponse;
import com.eventsphere.eventsphere.common.exception.GlobalExceptionHandler;
import com.eventsphere.eventsphere.config.SecurityConfig;
import com.eventsphere.eventsphere.user.entity.User;
import com.eventsphere.eventsphere.user.entity.UserRole;
import com.eventsphere.eventsphere.user.entity.UserStatus;
import com.eventsphere.eventsphere.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({BookingController.class, OrganizerBookingController.class})
@Import({
        SecurityConfig.class,
        JwtService.class,
        JwtAuthenticationFilter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
@ActiveProfiles("test")
class BookingControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private BookingService bookingService;

    @MockitoBean
    private UserRepository userRepository;

    @Test
    void unauthenticatedBookingRequestsAreRejected() throws Exception {
        mockMvc.perform(get("/api/v1/bookings/me"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventId\":\"" + UUID.randomUUID() + "\",\"items\":[{\"ticketTypeId\":\"" + UUID.randomUUID() + "\",\"quantity\":1}]}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void attendeeCanBookAndViewOwnHistoryButCannotAccessOrganizerBookings() throws Exception {
        User attendee = new User();
        attendee.setId(UUID.randomUUID());
        attendee.setEmail("att@test.com");
        attendee.setFullName("Attendee");
        attendee.setPasswordHash("hash");
        attendee.setRole(UserRole.ATTENDEE);
        attendee.setStatus(UserStatus.ACTIVE);
        attendee.setEmailVerified(true);

        String jwt = jwtService.generateAccessToken(attendee);
        UUID eventId = UUID.randomUUID();
        UUID bookingId = UUID.randomUUID();

        when(userRepository.findById(attendee.getId())).thenReturn(Optional.of(attendee));
        when(bookingService.createBooking(eq(attendee.getId()), any(), eq("key-123")))
                .thenReturn(new BookingDetailResponse(
                        bookingId, "ES-20261215-TEST0001", attendee.getId(), "att@test.com", "Attendee",
                        eventId, "Tech Summit", "tech-summit", Instant.now().plusSeconds(3600), "UTC",
                        BookingStatus.PENDING, new BigDecimal("500.0000"), new BigDecimal("25.0000"),
                        new BigDecimal("475.0000"), "ETB", Instant.now().plusSeconds(900),
                        null, null, null, List.of(), Instant.now()
                ));
        when(bookingService.listMyBookings(eq(attendee.getId()), any()))
                .thenReturn(new PagedResponse<>(List.of(), 0, 20, 0, 0, true));

        mockMvc.perform(post("/api/v1/bookings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt)
                        .header("Idempotency-Key", "key-123")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventId\":\"" + eventId + "\",\"items\":[{\"ticketTypeId\":\"" + UUID.randomUUID() + "\",\"quantity\":1}]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.bookingReference").value("ES-20261215-TEST0001"));

        mockMvc.perform(get("/api/v1/bookings/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/organizer/events/" + eventId + "/bookings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                .andExpect(status().isForbidden());
    }
}
