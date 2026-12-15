package com.eventsphere.eventsphere.payment.controller;

import com.eventsphere.eventsphere.auth.security.JwtAuthenticationFilter;
import com.eventsphere.eventsphere.auth.security.RestAccessDeniedHandler;
import com.eventsphere.eventsphere.auth.security.RestAuthenticationEntryPoint;
import com.eventsphere.eventsphere.auth.service.JwtService;
import com.eventsphere.eventsphere.common.dto.PagedResponse;
import com.eventsphere.eventsphere.common.exception.GlobalExceptionHandler;
import com.eventsphere.eventsphere.config.SecurityConfig;
import com.eventsphere.eventsphere.payment.dto.PaymentResponse;
import com.eventsphere.eventsphere.payment.entity.PaymentProviderType;
import com.eventsphere.eventsphere.payment.entity.PaymentStatus;
import com.eventsphere.eventsphere.payment.service.PaymentService;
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
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest({PaymentController.class, PaymentWebhookController.class, AdminPaymentController.class})
@Import({
        SecurityConfig.class,
        JwtService.class,
        JwtAuthenticationFilter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
@ActiveProfiles("test")
class PaymentControllerSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private PaymentService paymentService;

    @MockitoBean
    private UserRepository userRepository;

    @Test
    void webhookEndpointIsPubliclyReachableForSignatureVerification() throws Exception {
        doNothing().when(paymentService).handleWebhook(eq(PaymentProviderType.SANDBOX), any(), any());

        mockMvc.perform(post("/api/v1/payments/webhooks/sandbox")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventId\":\"e1\",\"paymentReference\":\"PAY-1\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void refundAndAdminPaymentsEnforceRbac() throws Exception {
        User attendee = buildUser(UserRole.ATTENDEE, "att@test.com");
        User organizer = buildUser(UserRole.ORGANIZER, "org@test.com");
        User admin = buildUser(UserRole.SUPER_ADMIN, "admin@test.com");

        when(userRepository.findById(attendee.getId())).thenReturn(Optional.of(attendee));
        when(userRepository.findById(organizer.getId())).thenReturn(Optional.of(organizer));
        when(userRepository.findById(admin.getId())).thenReturn(Optional.of(admin));

        mockMvc.perform(post("/api/v1/payments/PAY-1/refund")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtService.generateAccessToken(attendee))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":100.00,\"reason\":\"Request\"}"))
                .andExpect(status().isForbidden());

        when(paymentService.refundPayment(eq(organizer.getId()), eq(UserRole.ORGANIZER), eq("PAY-1"), any()))
                .thenReturn(new PaymentResponse(
                        UUID.randomUUID(), UUID.randomUUID(), "ES-1", attendee.getId(), PaymentProviderType.SANDBOX,
                        "PAY-1", "SBX-1", null, new BigDecimal("100.00"), BigDecimal.ZERO, new BigDecimal("100.00"),
                        "ETB", PaymentStatus.REFUNDED, Instant.now(), null, Instant.now()
                ));

        mockMvc.perform(post("/api/v1/payments/PAY-1/refund")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtService.generateAccessToken(organizer))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"amount\":100.00,\"reason\":\"Cancelled\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/admin/payments")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtService.generateAccessToken(organizer)))
                .andExpect(status().isForbidden());

        when(paymentService.listPaymentsForAdmin(any(), any()))
                .thenReturn(new PagedResponse<>(List.of(), 0, 20, 0, 0, true));

        mockMvc.perform(get("/api/v1/admin/payments")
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
