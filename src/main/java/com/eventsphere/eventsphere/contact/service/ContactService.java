package com.eventsphere.eventsphere.contact.service;

import com.eventsphere.eventsphere.common.dto.PagedResponse;
import com.eventsphere.eventsphere.common.exception.ResourceNotFoundException;
import com.eventsphere.eventsphere.config.AppProperties;
import com.eventsphere.eventsphere.contact.dto.ContactMessageResponse;
import com.eventsphere.eventsphere.contact.dto.ContactSubmissionRequest;
import com.eventsphere.eventsphere.contact.entity.ContactMessage;
import com.eventsphere.eventsphere.contact.entity.ContactMessageStatus;
import com.eventsphere.eventsphere.contact.repository.ContactMessageRepository;
import com.eventsphere.eventsphere.user.entity.User;
import com.eventsphere.eventsphere.user.repository.UserRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
public class ContactService {

    private final ContactMessageRepository contactRepository;
    private final UserRepository userRepository;
    private final JavaMailSender mailSender;
    private final AppProperties appProperties;

    public ContactService(
            ContactMessageRepository contactRepository,
            UserRepository userRepository,
            JavaMailSender mailSender,
            AppProperties appProperties
    ) {
        this.contactRepository = contactRepository;
        this.userRepository = userRepository;
        this.mailSender = mailSender;
        this.appProperties = appProperties;
    }

    @Transactional
    public ContactMessageResponse submit(UUID optionalUserId, ContactSubmissionRequest request) {
        ContactMessage msg = new ContactMessage();
        if (optionalUserId != null) {
            userRepository.findById(optionalUserId).ifPresent(msg::setUser);
        }
        msg.setSenderName(request.name().trim());
        msg.setSenderEmail(request.email().trim().toLowerCase());
        msg.setSubject(request.subject().trim());
        msg.setCategory(request.category() != null && !request.category().isBlank() ? request.category().trim() : "GENERAL");
        msg.setMessage(request.message().trim());
        msg.setStatus(ContactMessageStatus.OPEN);

        ContactMessage saved = contactRepository.save(msg);
        dispatchSupportEmail(saved);
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<ContactMessageResponse> listMine(UUID userId) {
        return contactRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public PagedResponse<ContactMessageResponse> listForAdmin(ContactMessageStatus status, Pageable pageable) {
        Page<ContactMessage> page = status == null
                ? contactRepository.findAllByOrderByCreatedAtDesc(pageable)
                : contactRepository.findByStatusOrderByCreatedAtDesc(status, pageable);
        return PagedResponse.from(page.map(this::toResponse));
    }

    @Transactional
    public ContactMessageResponse replyAsAdmin(UUID adminId, UUID messageId, String replyText) {
        ContactMessage msg = contactRepository.findById(messageId)
                .orElseThrow(() -> new ResourceNotFoundException("Contact message not found"));
        User admin = userRepository.findById(adminId)
                .orElseThrow(() -> new ResourceNotFoundException("Admin user not found"));

        msg.setAdminReply(replyText.trim());
        msg.setRepliedBy(admin);
        msg.setRepliedAt(Instant.now());
        msg.setStatus(ContactMessageStatus.RESOLVED);
        ContactMessage saved = contactRepository.save(msg);

        sendEmailQuietly(
                saved.getSenderEmail(),
                "Re: " + saved.getSubject() + " [EventSphere Support]",
                "Hello " + saved.getSenderName() + ",\n\n"
                        + saved.getAdminReply()
                        + "\n\n--\nEventSphere Support Team"
        );
        return toResponse(saved);
    }

    @Transactional
    public ContactMessageResponse updateStatus(UUID messageId, ContactMessageStatus status) {
        ContactMessage msg = contactRepository.findById(messageId)
                .orElseThrow(() -> new ResourceNotFoundException("Contact message not found"));
        msg.setStatus(status);
        return toResponse(contactRepository.save(msg));
    }

    private void dispatchSupportEmail(ContactMessage saved) {
        if (!appProperties.getMail().isEnabled()) {
            return;
        }
        String supportInbox = appProperties.getMail().getFrom();
        sendEmailQuietly(
                supportInbox,
                "[EventSphere Inquiry - " + saved.getCategory() + "] " + saved.getSubject(),
                "From: " + saved.getSenderName() + " <" + saved.getSenderEmail() + ">\n\n" + saved.getMessage()
        );
        sendEmailQuietly(
                saved.getSenderEmail(),
                "We received your message: " + saved.getSubject(),
                "Hello " + saved.getSenderName() + ",\n\n"
                        + "Thank you for contacting EventSphere Support. Our team has received your inquiry (#"
                        + saved.getId() + ") and will respond shortly."
        );
    }

    private void sendEmailQuietly(String to, String subject, String body) {
        if (!appProperties.getMail().isEnabled()) {
            return;
        }
        try {
            SimpleMailMessage mail = new SimpleMailMessage();
            mail.setFrom(appProperties.getMail().getFrom());
            mail.setTo(to);
            mail.setSubject(subject);
            mail.setText(body);
            mailSender.send(mail);
        } catch (MailException ex) {
            log.warn("Failed to deliver support email to {}: {}", to, ex.getMessage());
        }
    }

    private ContactMessageResponse toResponse(ContactMessage m) {
        return new ContactMessageResponse(
                m.getId(),
                m.getSenderName(),
                m.getSenderEmail(),
                m.getSubject(),
                m.getCategory(),
                m.getMessage(),
                m.getStatus(),
                m.getAdminReply(),
                m.getRepliedAt(),
                m.getCreatedAt()
        );
    }
}
