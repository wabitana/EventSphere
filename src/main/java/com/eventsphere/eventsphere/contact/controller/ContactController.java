package com.eventsphere.eventsphere.contact.controller;

import com.eventsphere.eventsphere.auth.security.SecurityUtils;
import com.eventsphere.eventsphere.auth.security.UserPrincipal;
import com.eventsphere.eventsphere.common.dto.ApiResponse;
import com.eventsphere.eventsphere.common.dto.PagedResponse;
import com.eventsphere.eventsphere.contact.dto.ContactMessageResponse;
import com.eventsphere.eventsphere.contact.dto.ContactReplyRequest;
import com.eventsphere.eventsphere.contact.dto.ContactSubmissionRequest;
import com.eventsphere.eventsphere.contact.entity.ContactMessageStatus;
import com.eventsphere.eventsphere.contact.service.ContactService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Contact Support", description = "Public contact inquiries and Super Admin support inbox")
public class ContactController {

    private final ContactService contactService;

    public ContactController(ContactService contactService) {
        this.contactService = contactService;
    }

    @PostMapping("/contact")
    @Operation(summary = "Submit a contact support inquiry")
    public ResponseEntity<ApiResponse<ContactMessageResponse>> submit(
            @Valid @RequestBody ContactSubmissionRequest request
    ) {
        UUID userId = null;
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserPrincipal principal) {
            userId = principal.getId();
        }
        ContactMessageResponse saved = contactService.submit(userId, request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok("Your message has been sent to EventSphere Support.", saved));
    }

    @GetMapping("/contact/me")
    @Operation(summary = "List contact inquiries submitted by the authenticated user")
    public ResponseEntity<ApiResponse<List<ContactMessageResponse>>> myInquiries() {
        return ResponseEntity.ok(ApiResponse.ok(contactService.listMine(SecurityUtils.currentUserId())));
    }

    @GetMapping("/admin/contact-messages")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Operation(summary = "List contact inquiries for Super Admin")
    public ResponseEntity<ApiResponse<PagedResponse<ContactMessageResponse>>> adminList(
            @RequestParam(required = false) ContactMessageStatus status,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        return ResponseEntity.ok(ApiResponse.ok(contactService.listForAdmin(status, pageable)));
    }

    @PostMapping("/admin/contact-messages/{id}/reply")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Operation(summary = "Reply to a contact inquiry via email and mark resolved")
    public ResponseEntity<ApiResponse<ContactMessageResponse>> adminReply(
            @PathVariable UUID id,
            @Valid @RequestBody ContactReplyRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Reply emailed and ticket resolved",
                contactService.replyAsAdmin(SecurityUtils.currentUserId(), id, request.reply())
        ));
    }

    @PatchMapping("/admin/contact-messages/{id}/status")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Operation(summary = "Update contact inquiry status")
    public ResponseEntity<ApiResponse<ContactMessageResponse>> adminStatus(
            @PathVariable UUID id,
            @RequestBody Map<String, String> body
    ) {
        ContactMessageStatus status = ContactMessageStatus.valueOf(body.getOrDefault("status", "IN_PROGRESS"));
        return ResponseEntity.ok(ApiResponse.ok("Status updated", contactService.updateStatus(id, status)));
    }
}
