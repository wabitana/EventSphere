package com.eventsphere.eventsphere.checkin.controller;

import com.eventsphere.eventsphere.auth.security.SecurityUtils;
import com.eventsphere.eventsphere.auth.security.UserPrincipal;
import com.eventsphere.eventsphere.checkin.dto.AttendanceSheetResponse;
import com.eventsphere.eventsphere.checkin.dto.AttendanceStatsResponse;
import com.eventsphere.eventsphere.checkin.dto.CheckinLogResponse;
import com.eventsphere.eventsphere.checkin.dto.CheckinVerifyResponse;
import com.eventsphere.eventsphere.checkin.dto.VerifyCheckinRequest;
import com.eventsphere.eventsphere.checkin.service.CheckinService;
import com.eventsphere.eventsphere.checkin.service.StaffAssignmentService;
import com.eventsphere.eventsphere.common.dto.ApiResponse;
import com.eventsphere.eventsphere.common.dto.PagedResponse;
import com.eventsphere.eventsphere.event.dto.EventSummaryResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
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
@RequestMapping("/api/v1/checkin")
@PreAuthorize("hasAnyRole('EVENT_STAFF', 'ORGANIZER', 'SUPER_ADMIN')")
@Tag(name = "Check-In", description = "Event staff QR scanning, ticket validation, and attendance tracking")
public class CheckinController {

    private final CheckinService checkinService;
    private final StaffAssignmentService staffAssignmentService;

    public CheckinController(CheckinService checkinService, StaffAssignmentService staffAssignmentService) {
        this.checkinService = checkinService;
        this.staffAssignmentService = staffAssignmentService;
    }

    @GetMapping("/assigned-events")
    @Operation(summary = "List events assigned to the authenticated staff member or owned by organizer")
    public ResponseEntity<ApiResponse<List<EventSummaryResponse>>> assignedEvents() {
        UserPrincipal principal = SecurityUtils.currentPrincipal();
        return ResponseEntity.ok(ApiResponse.ok(
                staffAssignmentService.listAssignedEvents(principal.getId(), principal.getRole())
        ));
    }

    @PostMapping("/verify")
    @Operation(summary = "Atomically validate and check in a digital ticket QR code")
    public ResponseEntity<ApiResponse<CheckinVerifyResponse>> verify(@Valid @RequestBody VerifyCheckinRequest request) {
        UserPrincipal principal = SecurityUtils.currentPrincipal();
        CheckinVerifyResponse response = checkinService.verifyAndCheckIn(
                principal.getId(), principal.getRole(), request
        );
        return ResponseEntity.ok(ApiResponse.ok("Check-in confirmed", response));
    }

    @GetMapping("/events/{eventId}/history")
    @Operation(summary = "View check-in scan audit history for an assigned event")
    public ResponseEntity<ApiResponse<PagedResponse<CheckinLogResponse>>> history(
            @PathVariable UUID eventId,
            @PageableDefault(size = 20) Pageable pageable
    ) {
        UserPrincipal principal = SecurityUtils.currentPrincipal();
        return ResponseEntity.ok(ApiResponse.ok(
                checkinService.getCheckinHistory(principal.getId(), principal.getRole(), eventId, pageable)
        ));
    }

    @GetMapping("/events/{eventId}/stats")
    @Operation(summary = "Get real-time attendance statistics for an assigned event")
    public ResponseEntity<ApiResponse<AttendanceStatsResponse>> stats(@PathVariable UUID eventId) {
        UserPrincipal principal = SecurityUtils.currentPrincipal();
        return ResponseEntity.ok(ApiResponse.ok(
                checkinService.getAttendanceStats(principal.getId(), principal.getRole(), eventId)
        ));
    }

    @GetMapping("/events/{eventId}/attendance-sheet")
    @Operation(summary = "Generate full attendance sheet with tier breakdown and attendee check-in timestamps")
    public ResponseEntity<ApiResponse<AttendanceSheetResponse>> attendanceSheet(@PathVariable UUID eventId) {
        UserPrincipal principal = SecurityUtils.currentPrincipal();
        return ResponseEntity.ok(ApiResponse.ok(
                checkinService.getAttendanceSheet(principal.getId(), principal.getRole(), eventId)
        ));
    }

    @GetMapping(value = "/events/{eventId}/attendance-export", produces = "text/csv")
    @Operation(summary = "Export generated event attendance sheet as CSV")
    public ResponseEntity<byte[]> exportAttendanceCsv(@PathVariable UUID eventId) {
        UserPrincipal principal = SecurityUtils.currentPrincipal();
        CheckinService.AttendanceCsvExport export = checkinService.exportAttendanceCsv(
                principal.getId(), principal.getRole(), eventId
        );
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("attendance-" + export.eventSlug() + ".csv").build().toString()
                )
                .body(export.csvContent().getBytes(StandardCharsets.UTF_8));
    }
}
