package com.eventsphere.eventsphere.auth.service;

import com.eventsphere.eventsphere.config.AppProperties;
import com.eventsphere.eventsphere.user.entity.User;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * Dispatches authentication emails (verification and password reset) without logging sensitive tokens.
 */
@Slf4j
@Service
public class AuthEmailDispatcher {

    private final JavaMailSender mailSender;
    private final AppProperties appProperties;

    public AuthEmailDispatcher(JavaMailSender mailSender, AppProperties appProperties) {
        this.mailSender = mailSender;
        this.appProperties = appProperties;
    }

    public void sendVerificationEmail(User user, String rawToken) {
        String link = UriComponentsBuilder.fromUriString(appProperties.getFrontendUrl())
                .path("/verify-email")
                .queryParam("token", rawToken)
                .build()
                .toUriString();

        String body = """
                Hello %s,

                Please verify your EventSphere email address by opening the link below:
                %s

                This link expires in %d hours. If you did not create an account, you can ignore this message.
                """.formatted(
                user.getFullName(),
                link,
                appProperties.getSecurity().getEmailVerificationTtlSeconds() / 3600
        );

        sendMail(user.getId().toString(), user.getEmail(), "Verify your EventSphere account", body);
    }

    public void sendPasswordResetEmail(User user, String rawToken) {
        String link = UriComponentsBuilder.fromUriString(appProperties.getFrontendUrl())
                .path("/reset-password")
                .queryParam("token", rawToken)
                .build()
                .toUriString();

        String body = """
                Hello %s,

                We received a request to reset your EventSphere password. Use the link below to choose a new password:
                %s

                This link expires in %d minutes. If you did not request a password reset, you can safely ignore this email.
                """.formatted(
                user.getFullName(),
                link,
                appProperties.getSecurity().getPasswordResetTtlSeconds() / 60
        );

        sendMail(user.getId().toString(), user.getEmail(), "Reset your EventSphere password", body);
    }

    public void sendTwoFactorOtpEmail(User user, String otpCode) {
        String body = """
                Hello %s,

                Your EventSphere two-factor verification code is: %s

                This code expires in 5 minutes. Never share this code with anyone.
                """.formatted(user.getFullName(), otpCode);

        sendMail(user.getId().toString(), user.getEmail(), "Your EventSphere 2FA Verification Code", body);
    }

    public void sendLoginAlertEmail(User user, String clientIp, String userAgent) {
        String body = """
                Hello %s,

                A new sign-in to your EventSphere account succeeded.
                IP Address: %s
                Device/Browser: %s

                If this was not you, sign out of all sessions and reset your password immediately.
                """.formatted(
                user.getFullName(),
                clientIp != null ? clientIp : "Unknown",
                userAgent != null ? userAgent : "Unknown"
        );

        sendMail(user.getId().toString(), user.getEmail(), "New Sign-In to Your EventSphere Account", body);
    }

    private void sendMail(String userId, String recipientEmail, String subject, String body) {
        if (!appProperties.getMail().isEnabled()) {
            log.debug("Mail delivery disabled; skipped sending '{}' for user {}", subject, userId);
            return;
        }
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(appProperties.getMail().getFrom());
            message.setTo(recipientEmail);
            message.setSubject(subject);
            message.setText(body);
            mailSender.send(message);
        } catch (MailException ex) {
            log.error("Failed to send auth email '{}' for user {}: {}", subject, userId, ex.getMessage());
        }
    }
}
