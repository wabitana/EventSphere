package com.eventsphere.eventsphere.checkin.controller;

import com.eventsphere.eventsphere.auth.security.JwtAuthenticationFilter;
import com.eventsphere.eventsphere.auth.security.RestAccessDeniedHandler;
import com.eventsphere.eventsphere.auth.security.RestAuthenticationEntryPoint;
import com.eventsphere.eventsphere.auth.service.JwtService;
import com.eventsphere.eventsphere.checkin.dto.CheckinVerifyResponse;
import com.eventsphere.eventsphere.checkin.entity.CheckinResult;
import com.eventsphere.eventsphere.checkin.service.CheckinService;
import com.eventsphere.eventsphere.checkin.service.StaffAssignmentService;
import com.eventsphere.eventsphere.common.exception.GlobalExceptionHandler;
import com.eventsphere.eventsphere.config.SecurityConfig;
import com.eventsphere.eventsphere.ticket.controller.TicketController;
import com.eventsphere.eventsphere.ticket.service.IssuedTicketService;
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

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({CheckinController.class, OrganizerStaffController.class, TicketController.class})
@Import({
        SecurityConfig.class,
        JwtService.class,
        JwtAuthenticationFilter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
@ActiveProfiles("test")
class CheckinAndTicketSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private CheckinService checkinService;

    @MockitoBean
    private StaffAssignmentService staffAssignmentService;

    @MockitoBean
    private IssuedTicketService issuedTicketService;

    @MockitoBean
    private UserRepository userRepository;

    @Test
    void enforcesCheckinStaffRoleAndAttendeeQrDownload() throws Exception {
        User attendee = buildUser(UserRole.ATTENDEE, "att@test.com");
        User staff = buildUser(UserRole.EVENT_STAFF, "staff@test.com");

        when(userRepository.findById(attendee.getId())).thenReturn(Optional.of(attendee));
        when(userRepository.findById(staff.getId())).thenReturn(Optional.of(staff));

        UUID eventId = UUID.randomUUID();
        UUID ticketId = UUID.randomUUID();
        String verifyBody = "{\"eventId\":\"" + eventId + "\",\"qrCode\":\"EST1.abc\"}";

        // Attendee cannot perform check-in
        mockMvc.perform(post("/api/v1/checkin/verify")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtService.generateAccessToken(attendee))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(verifyBody))
                .andExpect(status().isForbidden());

        // Event staff cannot assign staff (organizer only)
        mockMvc.perform(get("/api/v1/organizer/events/" + eventId + "/staff")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtService.generateAccessToken(staff)))
                .andExpect(status().isForbidden());

        // Event staff can verify check-in
        when(checkinService.verifyAndCheckIn(eq(staff.getId()), eq(UserRole.EVENT_STAFF), any()))
                .thenReturn(new CheckinVerifyResponse(
                        true, CheckinResult.SUCCESS, "ES-TKT-1", "Regular", "Jane", Instant.now(), "Check-in confirmed"
                ));

        mockMvc.perform(post("/api/v1/checkin/verify")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtService.generateAccessToken(staff))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(verifyBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.valid").value(true));

        // Attendee can download their ticket QR PNG
        when(issuedTicketService.getMyTicketQrPng(attendee.getId(), ticketId))
                .thenReturn(new IssuedTicketService.QrTicketDownload(new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47}, "ES-TKT-1"));

        mockMvc.perform(get("/api/v1/tickets/" + ticketId + "/qr")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtService.generateAccessToken(attendee)))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.IMAGE_PNG));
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
