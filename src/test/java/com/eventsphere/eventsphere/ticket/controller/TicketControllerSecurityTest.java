package com.eventsphere.eventsphere.ticket.controller;

import com.eventsphere.eventsphere.auth.security.JwtAuthenticationFilter;
import com.eventsphere.eventsphere.auth.security.RestAccessDeniedHandler;
import com.eventsphere.eventsphere.auth.security.RestAuthenticationEntryPoint;
import com.eventsphere.eventsphere.auth.service.JwtService;
import com.eventsphere.eventsphere.common.exception.GlobalExceptionHandler;
import com.eventsphere.eventsphere.config.SecurityConfig;
import com.eventsphere.eventsphere.ticket.dto.TicketTypeResponse;
import com.eventsphere.eventsphere.ticket.entity.TicketCategoryType;
import com.eventsphere.eventsphere.ticket.service.TicketTypeService;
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
import java.time.temporal.ChronoUnit;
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

@WebMvcTest({PublicTicketController.class, OrganizerTicketController.class})
@Import({
        SecurityConfig.class,
        JwtService.class,
        JwtAuthenticationFilter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
@ActiveProfiles("test")
class TicketControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private TicketTypeService ticketTypeService;

    @MockitoBean
    private UserRepository userRepository;

    @Test
    void publicTicketListingIsAccessibleWithoutAuth() throws Exception {
        UUID eventId = UUID.randomUUID();
        when(ticketTypeService.listPublicTicketTypes(eventId)).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/events/" + eventId + "/tickets"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    @Test
    void organizerTicketMutationRequiresOrganizerRole() throws Exception {
        UUID eventId = UUID.randomUUID();
        User attendee = buildUser(UserRole.ATTENDEE, "att@test.com");
        User organizer = buildUser(UserRole.ORGANIZER, "org@test.com");

        when(userRepository.findById(attendee.getId())).thenReturn(Optional.of(attendee));
        when(userRepository.findById(organizer.getId())).thenReturn(Optional.of(organizer));

        Instant start = Instant.now().plus(1, ChronoUnit.DAYS);
        String body = """
                {
                  "categoryType": "VIP",
                  "name": "VIP Pass",
                  "price": 1500.00,
                  "totalQuantity": 50,
                  "saleStartAt": "%s",
                  "saleEndAt": "%s",
                  "maxPerOrder": 4
                }
                """.formatted(start, start.plus(5, ChronoUnit.DAYS));

        mockMvc.perform(post("/api/v1/organizer/events/" + eventId + "/tickets")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtService.generateAccessToken(attendee))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden());

        when(ticketTypeService.createTicketType(eq(organizer.getId()), eq(eventId), any()))
                .thenReturn(new TicketTypeResponse(
                        UUID.randomUUID(), eventId, TicketCategoryType.VIP, "VIP Pass", null,
                        new BigDecimal("1500.0000"), "ETB", 50, 50, 0, start, start.plus(5, ChronoUnit.DAYS), 4, true
                ));

        mockMvc.perform(post("/api/v1/organizer/events/" + eventId + "/tickets")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtService.generateAccessToken(organizer))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.name").value("VIP Pass"));
    }

    private User buildUser(UserRole role, String email) {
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
}
