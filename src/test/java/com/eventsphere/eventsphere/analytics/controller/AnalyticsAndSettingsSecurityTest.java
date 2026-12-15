package com.eventsphere.eventsphere.analytics.controller;

import com.eventsphere.eventsphere.analytics.dto.AdminAnalyticsResponse;
import com.eventsphere.eventsphere.analytics.dto.OrganizerAnalyticsResponse;
import com.eventsphere.eventsphere.analytics.service.AnalyticsService;
import com.eventsphere.eventsphere.auth.security.JwtAuthenticationFilter;
import com.eventsphere.eventsphere.auth.security.RestAccessDeniedHandler;
import com.eventsphere.eventsphere.auth.security.RestAuthenticationEntryPoint;
import com.eventsphere.eventsphere.auth.service.JwtService;
import com.eventsphere.eventsphere.common.controller.AdminSettingsController;
import com.eventsphere.eventsphere.common.dto.PagedResponse;
import com.eventsphere.eventsphere.common.exception.GlobalExceptionHandler;
import com.eventsphere.eventsphere.common.service.PlatformSettingService;
import com.eventsphere.eventsphere.config.SecurityConfig;
import com.eventsphere.eventsphere.review.controller.ReviewController;
import com.eventsphere.eventsphere.review.service.ReviewService;
import com.eventsphere.eventsphere.user.entity.User;
import com.eventsphere.eventsphere.user.entity.UserRole;
import com.eventsphere.eventsphere.user.entity.UserStatus;
import com.eventsphere.eventsphere.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({AnalyticsController.class, AdminSettingsController.class, ReviewController.class})
@Import({
        SecurityConfig.class,
        JwtService.class,
        JwtAuthenticationFilter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
@ActiveProfiles("test")
class AnalyticsAndSettingsSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private AnalyticsService analyticsService;

    @MockitoBean
    private PlatformSettingService settingService;

    @MockitoBean
    private ReviewService reviewService;

    @MockitoBean
    private UserRepository userRepository;

    @Test
    void enforcesRbacAcrossAnalyticsSettingsAndPublicReviews() throws Exception {
        User attendee = buildUser(UserRole.ATTENDEE, "att@test.com");
        User organizer = buildUser(UserRole.ORGANIZER, "org@test.com");
        User admin = buildUser(UserRole.SUPER_ADMIN, "admin@test.com");

        when(userRepository.findById(attendee.getId())).thenReturn(Optional.of(attendee));
        when(userRepository.findById(organizer.getId())).thenReturn(Optional.of(organizer));
        when(userRepository.findById(admin.getId())).thenReturn(Optional.of(admin));

        when(reviewService.listEventReviews(any(), any())).thenReturn(new PagedResponse<>(List.of(), 0, 10, 0, 0, true));
        mockMvc.perform(get("/api/v1/reviews/event/" + UUID.randomUUID())).andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/analytics/organizer")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtService.generateAccessToken(attendee)))
                .andExpect(status().isForbidden());

        when(analyticsService.getOrganizerAnalytics(organizer.getId())).thenReturn(new OrganizerAnalyticsResponse(
                1, 1, 2, 3, 2, 66.67, BigDecimal.TEN, BigDecimal.ONE, BigDecimal.ZERO, BigDecimal.valueOf(9),
                "ETB", List.of(), List.of()
        ));
        mockMvc.perform(get("/api/v1/analytics/organizer")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtService.generateAccessToken(organizer)))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/admin/settings")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtService.generateAccessToken(organizer)))
                .andExpect(status().isForbidden());

        when(analyticsService.getAdminAnalytics()).thenReturn(new AdminAnalyticsResponse(
                10, 2, 8, 4, 2, 5, BigDecimal.TEN, BigDecimal.ONE, BigDecimal.ZERO, BigDecimal.TEN, "ETB", List.of()
        ));
        mockMvc.perform(get("/api/v1/analytics/admin")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtService.generateAccessToken(admin)))
                .andExpect(status().isOk());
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
