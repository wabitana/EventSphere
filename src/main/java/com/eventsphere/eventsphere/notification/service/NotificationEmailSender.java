package com.eventsphere.eventsphere.notification.service;

import com.eventsphere.eventsphere.config.AppProperties;
import com.eventsphere.eventsphere.notification.repository.NotificationRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.UUID;

/**
 * Dispatches transactional notification emails asynchronously so HTTP requests stay fast.
 */
@Slf4j
@Service
public class NotificationEmailSender {

    private final JavaMailSender mailSender;
    private final AppProperties appProperties;
    private final NotificationRepository notificationRepository;

    public NotificationEmailSender(
            JavaMailSender mailSender,
            AppProperties appProperties,
            NotificationRepository notificationRepository
    ) {
        this.mailSender = mailSender;
        this.appProperties = appProperties;
        this.notificationRepository = notificationRepository;
    }

    @Async
    public void sendEmailAsync(UUID notificationId, String recipientEmail, String subject, String body) {
        if (!appProperties.getMail().isEnabled()) {
            return;
        }
        try {
            SimpleMailMessage mail = new SimpleMailMessage();
            mail.setFrom(appProperties.getMail().getFrom());
            mail.setTo(recipientEmail);
            mail.setSubject(subject);
            mail.setText(body);
            mailSender.send(mail);

            notificationRepository.findById(notificationId).ifPresent(n -> {
                n.setEmailSentAt(Instant.now());
                notificationRepository.save(n);
            });
        } catch (MailException ex) {
            log.warn("Async email delivery failed for notification {}: {}", notificationId, ex.getMessage());
        }
    }
}
