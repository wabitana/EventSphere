package com.eventsphere.eventsphere.auth.controller;

import com.eventsphere.eventsphere.auth.dto.RegisterRequest;
import com.eventsphere.eventsphere.auth.dto.RegisterResponse;
import com.eventsphere.eventsphere.auth.security.JwtAuthenticationFilter;
import com.eventsphere.eventsphere.auth.security.RestAccessDeniedHandler;
import com.eventsphere.eventsphere.auth.security.RestAuthenticationEntryPoint;
import com.eventsphere.eventsphere.auth.service.AuthService;
import com.eventsphere.eventsphere.auth.service.JwtService;
import com.eventsphere.eventsphere.common.dto.PagedResponse;
import com.eventsphere.eventsphere.common.exception.GlobalExceptionHandler;
import com.eventsphere.eventsphere.config.AppProperties;
import com.eventsphere.eventsphere.config.SecurityConfig;
import com.eventsphere.eventsphere.user.controller.AdminUserController;
import com.eventsphere.eventsphere.user.controller.UserController;
import com.eventsphere.eventsphere.user.dto.UserSummaryResponse;
import com.eventsphere.eventsphere.user.entity.User;
import com.eventsphere.eventsphere.user.entity.UserRole;
import com.eventsphere.eventsphere.user.entity.UserStatus;
import com.eventsphere.eventsphere.user.repository.UserRepository;
import com.eventsphere.eventsphere.user.service.UserService;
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
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({AuthController.class, UserController.class, AdminUserController.class})
@Import({
        SecurityConfig.class,
        JwtService.class,
        JwtAuthenticationFilter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
@ActiveProfiles("test")
class AuthAndRbacSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private AppProperties appProperties;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private UserRepository userRepository;

    private User attendeeUser;
    private User organizerUser;
    private User adminUser;

    @BeforeEach
    void setUpUsers() {
        attendeeUser = buildUser(UserRole.ATTENDEE, "attendee@test.com", UserStatus.ACTIVE);
        organizerUser = buildUser(UserRole.ORGANIZER, "organizer@test.com", UserStatus.ACTIVE);
        adminUser = buildUser(UserRole.SUPER_ADMIN, "admin@test.com", UserStatus.ACTIVE);
    }

    @Test
    void unauthenticatedRequestsToPrivateAndAdminRoutesReturn401Json() throws Exception {
        mockMvc.perform(get("/api/v1/users/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(get("/api/v1/admin/users"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void attendeeAndOrganizerCannotAccessAdminEndpoints() throws Exception {
        String attendeeJwt = jwtService.generateAccessToken(attendeeUser);
        String organizerJwt = jwtService.generateAccessToken(organizerUser);

        when(userRepository.findById(attendeeUser.getId())).thenReturn(Optional.of(attendeeUser));
        when(userRepository.findById(organizerUser.getId())).thenReturn(Optional.of(organizerUser));

        mockMvc.perform(get("/api/v1/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + attendeeJwt))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        mockMvc.perform(post("/api/v1/admin/organizers/" + UUID.randomUUID() + "/approve")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + organizerJwt))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void superAdminCanAccessAdminEndpointsAndAttendeeCanAccessOwnProfile() throws Exception {
        String adminJwt = jwtService.generateAccessToken(adminUser);
        String attendeeJwt = jwtService.generateAccessToken(attendeeUser);

        when(userRepository.findById(adminUser.getId())).thenReturn(Optional.of(adminUser));
        when(userRepository.findById(attendeeUser.getId())).thenReturn(Optional.of(attendeeUser));
        when(userService.listUsers(isNull(), any())).thenReturn(new PagedResponse<>(List.of(), 0, 20, 0, 0, true));
        when(userService.getCurrentProfile(attendeeUser.getId())).thenReturn(new UserSummaryResponse(
                attendeeUser.getId(),
                attendeeUser.getEmail(),
                attendeeUser.getFullName(),
                null,
                UserRole.ATTENDEE,
                UserStatus.ACTIVE,
                true,
                null,
                Instant.now()
        ));

        mockMvc.perform(get("/api/v1/admin/users")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));

        mockMvc.perform(get("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + attendeeJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value("attendee@test.com"));
    }

    @Test
    void suspendedUserWithExistingJwtIsRejectedImmediately() throws Exception {
        User suspended = buildUser(UserRole.ATTENDEE, "suspended@test.com", UserStatus.SUSPENDED);
        String jwt = jwtService.generateAccessToken(suspended);
        when(userRepository.findById(suspended.getId())).thenReturn(Optional.of(suspended));

        mockMvc.perform(get("/api/v1/users/me")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void publicRegisterEndpointIsAccessibleWithoutToken() throws Exception {
        UUID createdId = UUID.randomUUID();
        when(authService.register(any(RegisterRequest.class), any()))
                .thenReturn(new RegisterResponse(createdId, "new@test.com", UserRole.ATTENDEE, UserStatus.PENDING_VERIFICATION, true));

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "new@test.com",
                                  "password": "StrongPassword123!",
                                  "fullName": "New Attendee",
                                  "accountType": "ATTENDEE"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.email").value("new@test.com"));
    }

    private User buildUser(UserRole role, String email, UserStatus status) {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setEmail(email);
        user.setFullName("Test " + role.name());
        user.setPasswordHash("$2a$12$placeholderhash");
        user.setRole(role);
        user.setStatus(status);
        user.setEmailVerified(true);
        return user;
    }
}
