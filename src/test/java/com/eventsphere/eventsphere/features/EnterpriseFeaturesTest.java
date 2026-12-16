package com.eventsphere.eventsphere.features;

import com.eventsphere.eventsphere.auth.service.TotpService;
import com.eventsphere.eventsphere.booking.entity.Booking;
import com.eventsphere.eventsphere.booking.entity.BookingStatus;
import com.eventsphere.eventsphere.booking.repository.BookingRepository;
import com.eventsphere.eventsphere.common.exception.BadRequestException;
import com.eventsphere.eventsphere.config.AppProperties;
import com.eventsphere.eventsphere.contact.dto.ContactMessageResponse;
import com.eventsphere.eventsphere.contact.dto.ContactSubmissionRequest;
import com.eventsphere.eventsphere.contact.entity.ContactMessageStatus;
import com.eventsphere.eventsphere.contact.repository.ContactMessageRepository;
import com.eventsphere.eventsphere.contact.service.ContactService;
import com.eventsphere.eventsphere.event.dto.EventBudgetSummaryResponse;
import com.eventsphere.eventsphere.event.entity.Event;
import com.eventsphere.eventsphere.event.entity.EventExpense;
import com.eventsphere.eventsphere.event.repository.EventExpenseRepository;
import com.eventsphere.eventsphere.event.service.EventExpenseService;
import com.eventsphere.eventsphere.event.service.EventService;
import com.eventsphere.eventsphere.media.dto.MediaUploadResponse;
import com.eventsphere.eventsphere.media.entity.UploadedMedia;
import com.eventsphere.eventsphere.media.repository.UploadedMediaRepository;
import com.eventsphere.eventsphere.media.service.MediaService;
import com.eventsphere.eventsphere.user.dto.AdminCreateUserRequest;
import com.eventsphere.eventsphere.user.dto.UserSummaryResponse;
import com.eventsphere.eventsphere.user.entity.User;
import com.eventsphere.eventsphere.user.entity.UserRole;
import com.eventsphere.eventsphere.user.entity.UserStatus;
import com.eventsphere.eventsphere.user.mapper.UserMapper;
import com.eventsphere.eventsphere.user.repository.OrganizerProfileRepository;
import com.eventsphere.eventsphere.user.repository.UserRepository;
import com.eventsphere.eventsphere.user.service.UserService;
import com.eventsphere.eventsphere.auth.repository.RefreshTokenRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EnterpriseFeaturesTest {

    @Mock private ContactMessageRepository contactRepository;
    @Mock private UserRepository userRepository;
    @Mock private JavaMailSender mailSender;
    @Mock private UploadedMediaRepository mediaRepository;
    @Mock private OrganizerProfileRepository organizerProfileRepository;
    @Mock private RefreshTokenRepository refreshTokenRepository;
    @Mock private EventExpenseRepository expenseRepository;
    @Mock private EventService eventService;
    @Mock private BookingRepository bookingRepository;

    @Test
    void contactFormSavesOpenMessage() {
        AppProperties props = new AppProperties();
        ContactService service = new ContactService(contactRepository, userRepository, mailSender, props);

        when(contactRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        ContactMessageResponse res = service.submit(
                null,
                new ContactSubmissionRequest("Abel", "abel@example.com", "QR Help", "SUPPORT", "Need help with scanner")
        );

        assertEquals(ContactMessageStatus.OPEN, res.status());
        assertEquals("abel@example.com", res.senderEmail());
        verify(contactRepository).save(any());
    }

    @Test
    void mediaUploadValidatesPngSignatureAndRejectsFakeContent() {
        MediaService mediaService = new MediaService(mediaRepository, userRepository);
        UUID userId = UUID.randomUUID();

        MockMultipartFile fake = new MockMultipartFile("file", "bad.png", "image/png", "not-a-png-file-at-all".getBytes());
        assertThrows(BadRequestException.class, () -> mediaService.storeImage(userId, fake));

        User uploader = new User();
        uploader.setId(userId);
        when(userRepository.findById(userId)).thenReturn(Optional.of(uploader));
        when(mediaRepository.save(any())).thenAnswer(inv -> {
            UploadedMedia m = inv.getArgument(0);
            m.setId(UUID.randomUUID());
            return m;
        });

        byte[] pngHeader = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 1};
        MockMultipartFile validPng = new MockMultipartFile("file", "banner.png", "image/png", pngHeader);
        MediaUploadResponse stored = mediaService.storeImage(userId, validPng);
        assertTrue(stored.url().startsWith("/api/v1/uploads/"));
        assertEquals("image/png", stored.contentType());
    }

    @Test
    void totpServiceGeneratesValidBase32SecretAndRejectsInvalidCodes() {
        TotpService totp = new TotpService();
        String secret = totp.generateBase32Secret();
        assertEquals(32, secret.length());
        assertTrue(totp.buildOtpAuthUri("EventSphere", "admin@eventsphere.com", secret).startsWith("otpauth://totp/"));
        assertFalse(totp.verifyCode(secret, "abcdef"));
    }

    @Test
    void adminUserCrudPreventsDeletingSelfOrLastSuperAdmin() {
        PasswordEncoder encoder = new BCryptPasswordEncoder();
        UserService userService = new UserService(
                userRepository, organizerProfileRepository, refreshTokenRepository, encoder, new UserMapper()
        );

        UUID adminId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();

        User target = new User();
        target.setId(targetId);
        target.setEmail("onlyadmin@eventsphere.com");
        target.setRole(UserRole.SUPER_ADMIN);
        target.setStatus(UserStatus.ACTIVE);

        assertThrows(BadRequestException.class, () -> userService.deleteUserAsAdmin(adminId, adminId));
        when(userRepository.findById(targetId)).thenReturn(Optional.of(target));
        when(userRepository.countByRole(UserRole.SUPER_ADMIN)).thenReturn(1L);
        assertThrows(BadRequestException.class, () -> userService.deleteUserAsAdmin(adminId, targetId));

        when(userRepository.existsByEmailIgnoreCase("new@example.com")).thenReturn(false);
        when(userRepository.save(any())).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(UUID.randomUUID());
            return u;
        });
        UserSummaryResponse created = userService.createUserAsAdmin(
                new AdminCreateUserRequest("New User", "new@example.com", null, "Password123!", UserRole.ATTENDEE, true, null)
        );
        assertEquals(UserStatus.ACTIVE, created.status());
        assertTrue(created.emailVerified());
    }

    @Test
    void eventBudgetSummaryCalculatesNetProfitAccurately() {
        EventExpenseService service = new EventExpenseService(expenseRepository, eventService, bookingRepository, userRepository);
        UUID organizerId = UUID.randomUUID();
        UUID eventId = UUID.randomUUID();

        Event event = new Event();
        event.setId(eventId);
        event.setCurrency("ETB");

        Booking b = new Booking();
        b.setStatus(BookingStatus.CONFIRMED);
        b.setNetAmount(new BigDecimal("1000.0000"));

        EventExpense exp = new EventExpense();
        exp.setId(UUID.randomUUID());
        exp.setEvent(event);
        exp.setTitle("Sound System");
        exp.setCategory("AUDIO");
        exp.setAmount(new BigDecimal("350.0000"));
        exp.setCurrency("ETB");
        exp.setIncurredAt(Instant.now());

        when(eventService.loadOwnedEvent(organizerId, eventId)).thenReturn(event);
        when(expenseRepository.findByEventIdOrderByIncurredAtDesc(eventId)).thenReturn(List.of(exp));
        when(bookingRepository.findByEventIdOrderByCreatedAtDesc(any(), any())).thenReturn(new PageImpl<>(List.of(b)));

        EventBudgetSummaryResponse summary = service.getBudgetSummary(organizerId, eventId);
        assertEquals(0, new BigDecimal("1000.0000").compareTo(summary.netTicketRevenue()));
        assertEquals(0, new BigDecimal("350.0000").compareTo(summary.totalExpenses()));
        assertEquals(0, new BigDecimal("650.0000").compareTo(summary.netProfit()));
    }
}
