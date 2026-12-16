package com.eventsphere.eventsphere.event.controller;

import com.eventsphere.eventsphere.auth.security.SecurityUtils;
import com.eventsphere.eventsphere.common.dto.ApiResponse;
import com.eventsphere.eventsphere.event.dto.EventAnnouncementRequest;
import com.eventsphere.eventsphere.event.dto.EventAnnouncementResponse;
import com.eventsphere.eventsphere.event.dto.EventDetailResponse;
import com.eventsphere.eventsphere.event.dto.EventFaqRequest;
import com.eventsphere.eventsphere.event.dto.EventFaqResponse;
import com.eventsphere.eventsphere.event.dto.EventSessionRequest;
import com.eventsphere.eventsphere.event.dto.EventSessionResponse;
import com.eventsphere.eventsphere.event.service.EventExtrasService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Event Extras", description = "Agenda sessions, FAQs, organizer announcements, .ics export, and event cloning")
public class EventExtrasController {

    private final EventExtrasService extrasService;

    public EventExtrasController(EventExtrasService extrasService) {
        this.extrasService = extrasService;
    }

    @GetMapping("/events/{eventId}/sessions")
    @Operation(summary = "List agenda sessions for an event")
    public ResponseEntity<ApiResponse<List<EventSessionResponse>>> sessions(@PathVariable UUID eventId) {
        return ResponseEntity.ok(ApiResponse.ok(extrasService.listSessions(eventId)));
    }

    @PostMapping("/organizer/events/{eventId}/sessions")
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "Add an agenda session to an owned event")
    public ResponseEntity<ApiResponse<EventSessionResponse>> addSession(
            @PathVariable UUID eventId,
            @Valid @RequestBody EventSessionRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Session added",
                extrasService.addSession(SecurityUtils.currentUserId(), eventId, request)
        ));
    }

    @DeleteMapping("/organizer/events/{eventId}/sessions/{sessionId}")
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "Remove an agenda session")
    public ResponseEntity<ApiResponse<Void>> deleteSession(
            @PathVariable UUID eventId,
            @PathVariable UUID sessionId
    ) {
        extrasService.deleteSession(SecurityUtils.currentUserId(), eventId, sessionId);
        return ResponseEntity.ok(ApiResponse.ok("Session removed", null));
    }

    @GetMapping("/events/{eventId}/faqs")
    @Operation(summary = "List FAQs for an event")
    public ResponseEntity<ApiResponse<List<EventFaqResponse>>> faqs(@PathVariable UUID eventId) {
        return ResponseEntity.ok(ApiResponse.ok(extrasService.listFaqs(eventId)));
    }

    @PostMapping("/organizer/events/{eventId}/faqs")
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "Add an FAQ to an owned event")
    public ResponseEntity<ApiResponse<EventFaqResponse>> addFaq(
            @PathVariable UUID eventId,
            @Valid @RequestBody EventFaqRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "FAQ added",
                extrasService.addFaq(SecurityUtils.currentUserId(), eventId, request)
        ));
    }

    @DeleteMapping("/organizer/events/{eventId}/faqs/{faqId}")
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "Remove an FAQ from an owned event")
    public ResponseEntity<ApiResponse<Void>> deleteFaq(
            @PathVariable UUID eventId,
            @PathVariable UUID faqId
    ) {
        extrasService.deleteFaq(SecurityUtils.currentUserId(), eventId, faqId);
        return ResponseEntity.ok(ApiResponse.ok("FAQ removed", null));
    }

    @GetMapping("/events/{eventId}/announcements")
    @Operation(summary = "List organizer announcements for an event")
    public ResponseEntity<ApiResponse<List<EventAnnouncementResponse>>> announcements(@PathVariable UUID eventId) {
        return ResponseEntity.ok(ApiResponse.ok(extrasService.listAnnouncements(eventId)));
    }

    @PostMapping("/organizer/events/{eventId}/announcements")
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "Publish an announcement and notify confirmed attendees")
    public ResponseEntity<ApiResponse<EventAnnouncementResponse>> postAnnouncement(
            @PathVariable UUID eventId,
            @Valid @RequestBody EventAnnouncementRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Announcement sent",
                extrasService.postAnnouncement(SecurityUtils.currentUserId(), eventId, request)
        ));
    }

    @GetMapping(value = "/events/{eventId}/calendar.ics", produces = "text/calendar")
    @Operation(summary = "Download RFC 5545 .ics calendar invite for an event")
    public ResponseEntity<byte[]> calendarIcs(@PathVariable UUID eventId) {
        EventExtrasService.IcsCalendarResult result = extrasService.buildCalendarIcs(eventId);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/calendar; charset=UTF-8"))
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(result.slug() + ".ics").build().toString()
                )
                .body(result.icsContent().getBytes(StandardCharsets.UTF_8));
    }

    @PostMapping("/organizer/events/{eventId}/clone")
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "Clone an existing event into a new DRAFT template")
    public ResponseEntity<ApiResponse<EventDetailResponse>> cloneEvent(@PathVariable UUID eventId) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Event cloned as draft",
                extrasService.cloneEvent(SecurityUtils.currentUserId(), eventId)
        ));
    }
}
