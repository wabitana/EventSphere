package com.eventsphere.eventsphere.follow.controller;

import com.eventsphere.eventsphere.auth.security.SecurityUtils;
import com.eventsphere.eventsphere.auth.security.UserPrincipal;
import com.eventsphere.eventsphere.common.dto.ApiResponse;
import com.eventsphere.eventsphere.follow.dto.OrganizerFollowStatsResponse;
import com.eventsphere.eventsphere.follow.dto.PublicOrganizerProfileResponse;
import com.eventsphere.eventsphere.follow.service.FollowService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Organizers & Follows", description = "Public organizer profiles and attendee follow subscriptions")
public class FollowController {

    private final FollowService followService;

    public FollowController(FollowService followService) {
        this.followService = followService;
    }

    @GetMapping("/public/organizers/{organizerId}")
    @Operation(summary = "View public organizer profile, rating, followers, and published events")
    public ResponseEntity<ApiResponse<PublicOrganizerProfileResponse>> publicProfile(@PathVariable UUID organizerId) {
        return ResponseEntity.ok(ApiResponse.ok(followService.getPublicProfile(currentViewerIdOrNull(), organizerId)));
    }

    @GetMapping("/organizers/{organizerId}/followers/count")
    @Operation(summary = "Get follower count and viewer follow status for an organizer")
    public ResponseEntity<ApiResponse<OrganizerFollowStatsResponse>> followStats(@PathVariable UUID organizerId) {
        return ResponseEntity.ok(ApiResponse.ok(followService.getStats(currentViewerIdOrNull(), organizerId)));
    }

    @PostMapping("/organizers/{organizerId}/follow")
    @Operation(summary = "Follow an event organizer")
    public ResponseEntity<ApiResponse<OrganizerFollowStatsResponse>> follow(@PathVariable UUID organizerId) {
        UserPrincipal principal = SecurityUtils.currentPrincipal();
        return ResponseEntity.ok(ApiResponse.ok("Following organizer", followService.follow(principal.getId(), organizerId)));
    }

    @DeleteMapping("/organizers/{organizerId}/follow")
    @Operation(summary = "Unfollow an event organizer")
    public ResponseEntity<ApiResponse<OrganizerFollowStatsResponse>> unfollow(@PathVariable UUID organizerId) {
        UserPrincipal principal = SecurityUtils.currentPrincipal();
        return ResponseEntity.ok(ApiResponse.ok("Unfollowed organizer", followService.unfollow(principal.getId(), organizerId)));
    }

    @GetMapping("/follows/me")
    @Operation(summary = "List organizers followed by the authenticated user")
    public ResponseEntity<ApiResponse<List<OrganizerFollowStatsResponse>>> myFollowing() {
        UserPrincipal principal = SecurityUtils.currentPrincipal();
        return ResponseEntity.ok(ApiResponse.ok(followService.listMyFollowing(principal.getId())));
    }

    private UUID currentViewerIdOrNull() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserPrincipal principal) {
            return principal.getId();
        }
        return null;
    }
}
