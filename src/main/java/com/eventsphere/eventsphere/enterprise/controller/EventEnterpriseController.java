package com.eventsphere.eventsphere.enterprise.controller;

import com.eventsphere.eventsphere.auth.security.SecurityUtils;
import com.eventsphere.eventsphere.auth.security.UserPrincipal;
import com.eventsphere.eventsphere.common.dto.ApiResponse;
import com.eventsphere.eventsphere.enterprise.dto.CreateEventPollRequest;
import com.eventsphere.eventsphere.enterprise.dto.EventEnterpriseDetailResponse;
import com.eventsphere.eventsphere.enterprise.dto.EventEnterpriseMetaSummary;
import com.eventsphere.eventsphere.enterprise.dto.EventNetworkingProfileRequest;
import com.eventsphere.eventsphere.enterprise.dto.EventNetworkingProfileResponse;
import com.eventsphere.eventsphere.enterprise.dto.EventPollResponse;
import com.eventsphere.eventsphere.enterprise.dto.EventResourceRequest;
import com.eventsphere.eventsphere.enterprise.dto.EventResourceResponse;
import com.eventsphere.eventsphere.enterprise.dto.EventSponsorRequest;
import com.eventsphere.eventsphere.enterprise.dto.EventSponsorResponse;
import com.eventsphere.eventsphere.enterprise.dto.UpdateEventEnterpriseRequest;
import com.eventsphere.eventsphere.enterprise.dto.VotePollRequest;
import com.eventsphere.eventsphere.enterprise.service.EventEnterpriseService;
import com.eventsphere.eventsphere.interaction.dto.BatchEngagementRequest;
import com.eventsphere.eventsphere.user.entity.UserRole;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Event Enterprise Suite", description = "Hybrid/virtual event metadata, live audience polls, sponsors, resources, and attendee networking")
public class EventEnterpriseController {

    private final EventEnterpriseService enterpriseService;

    public EventEnterpriseController(EventEnterpriseService enterpriseService) {
        this.enterpriseService = enterpriseService;
    }

    @PostMapping("/events/enterprise/batch")
    @Operation(summary = "Fetch format, language, and view counts for event cards")
    public ResponseEntity<ApiResponse<Map<UUID, EventEnterpriseMetaSummary>>> batchMeta(
            @Valid @RequestBody BatchEngagementRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(enterpriseService.getBatchMeta(request.eventIds())));
    }

    @PostMapping("/events/{eventId}/view")
    @Operation(summary = "Increment public event view counter")
    public ResponseEntity<ApiResponse<Void>> recordView(@PathVariable UUID eventId) {
        enterpriseService.recordView(eventId);
        return ResponseEntity.ok(ApiResponse.ok(null));
    }

    @GetMapping("/events/{eventId}/enterprise")
    @Operation(summary = "Fetch hybrid/virtual stream info, sponsors, live polls, resources, and networking profiles")
    public ResponseEntity<ApiResponse<EventEnterpriseDetailResponse>> getEnterpriseDetails(@PathVariable UUID eventId) {
        var principalOpt = SecurityUtils.findCurrentPrincipal();
        UUID userId = principalOpt.map(UserPrincipal::getId).orElse(null);
        UserRole role = principalOpt.map(UserPrincipal::getRole).orElse(null);
        return ResponseEntity.ok(ApiResponse.ok(enterpriseService.getEnterpriseDetails(eventId, userId, role)));
    }

    @PutMapping("/organizer/events/{eventId}/enterprise")
    @PreAuthorize("hasRole('ORGANIZER')")
    @Operation(summary = "Update international format, virtual stream, language, age restriction, dress code, tags, refund policy, and accessibility notes")
    public ResponseEntity<ApiResponse<EventEnterpriseDetailResponse>> updateMeta(
            @PathVariable UUID eventId,
            @Valid @RequestBody UpdateEventEnterpriseRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Enterprise event settings updated",
                enterpriseService.updateMetadata(SecurityUtils.currentUserId(), eventId, request)
        ));
    }

    @PostMapping("/organizer/events/{eventId}/sponsors")
    @PreAuthorize("hasRole('ORGANIZER')")
    public ResponseEntity<ApiResponse<EventSponsorResponse>> addSponsor(
            @PathVariable UUID eventId,
            @Valid @RequestBody EventSponsorRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Sponsor added",
                enterpriseService.addSponsor(SecurityUtils.currentUserId(), eventId, request)
        ));
    }

    @DeleteMapping("/organizer/events/{eventId}/sponsors/{sponsorId}")
    @PreAuthorize("hasRole('ORGANIZER')")
    public ResponseEntity<ApiResponse<Void>> deleteSponsor(
            @PathVariable UUID eventId,
            @PathVariable UUID sponsorId
    ) {
        enterpriseService.deleteSponsor(SecurityUtils.currentUserId(), eventId, sponsorId);
        return ResponseEntity.ok(ApiResponse.ok("Sponsor removed", null));
    }

    @PostMapping("/organizer/events/{eventId}/polls")
    @PreAuthorize("hasRole('ORGANIZER')")
    public ResponseEntity<ApiResponse<EventPollResponse>> createPoll(
            @PathVariable UUID eventId,
            @Valid @RequestBody CreateEventPollRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Poll launched",
                enterpriseService.createPoll(SecurityUtils.currentUserId(), eventId, request)
        ));
    }

    @PatchMapping("/organizer/events/{eventId}/polls/{pollId}/toggle")
    @PreAuthorize("hasRole('ORGANIZER')")
    public ResponseEntity<ApiResponse<EventPollResponse>> togglePoll(
            @PathVariable UUID eventId,
            @PathVariable UUID pollId
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Poll status updated",
                enterpriseService.togglePollActive(SecurityUtils.currentUserId(), eventId, pollId)
        ));
    }

    @DeleteMapping("/organizer/events/{eventId}/polls/{pollId}")
    @PreAuthorize("hasRole('ORGANIZER')")
    public ResponseEntity<ApiResponse<Void>> deletePoll(
            @PathVariable UUID eventId,
            @PathVariable UUID pollId
    ) {
        enterpriseService.deletePoll(SecurityUtils.currentUserId(), eventId, pollId);
        return ResponseEntity.ok(ApiResponse.ok("Poll deleted", null));
    }

    @PostMapping("/events/{eventId}/polls/{pollId}/vote")
    @Operation(summary = "Cast or change vote on an active event audience poll")
    public ResponseEntity<ApiResponse<EventPollResponse>> votePoll(
            @PathVariable UUID eventId,
            @PathVariable UUID pollId,
            @Valid @RequestBody VotePollRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Vote recorded",
                enterpriseService.votePoll(SecurityUtils.currentUserId(), eventId, pollId, request.optionId())
        ));
    }

    @PostMapping("/organizer/events/{eventId}/resources")
    @PreAuthorize("hasRole('ORGANIZER')")
    public ResponseEntity<ApiResponse<EventResourceResponse>> addResource(
            @PathVariable UUID eventId,
            @Valid @RequestBody EventResourceRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Resource published",
                enterpriseService.addResource(SecurityUtils.currentUserId(), eventId, request)
        ));
    }

    @DeleteMapping("/organizer/events/{eventId}/resources/{resourceId}")
    @PreAuthorize("hasRole('ORGANIZER')")
    public ResponseEntity<ApiResponse<Void>> deleteResource(
            @PathVariable UUID eventId,
            @PathVariable UUID resourceId
    ) {
        enterpriseService.deleteResource(SecurityUtils.currentUserId(), eventId, resourceId);
        return ResponseEntity.ok(ApiResponse.ok("Resource removed", null));
    }

    @GetMapping("/events/{eventId}/networking")
    public ResponseEntity<ApiResponse<List<EventNetworkingProfileResponse>>> listNetworking(@PathVariable UUID eventId) {
        return ResponseEntity.ok(ApiResponse.ok(enterpriseService.listNetworking(eventId)));
    }

    @PostMapping("/events/{eventId}/networking")
    @Operation(summary = "Join or update your attendee networking card for this event")
    public ResponseEntity<ApiResponse<EventNetworkingProfileResponse>> joinNetworking(
            @PathVariable UUID eventId,
            @Valid @RequestBody EventNetworkingProfileRequest request
    ) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Networking profile saved",
                enterpriseService.upsertNetworking(SecurityUtils.currentUserId(), eventId, request)
        ));
    }

    @DeleteMapping("/events/{eventId}/networking/me")
    public ResponseEntity<ApiResponse<Void>> leaveNetworking(@PathVariable UUID eventId) {
        enterpriseService.removeMyNetworking(SecurityUtils.currentUserId(), eventId);
        return ResponseEntity.ok(ApiResponse.ok("Removed from networking directory", null));
    }
}
