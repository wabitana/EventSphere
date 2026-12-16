package com.eventsphere.eventsphere.checkin.service;

import com.eventsphere.eventsphere.checkin.dto.AttendanceRecordResponse;
import com.eventsphere.eventsphere.checkin.dto.AttendanceSheetResponse;
import com.eventsphere.eventsphere.checkin.dto.AttendanceStatsResponse;
import com.eventsphere.eventsphere.checkin.dto.CheckinLogResponse;
import com.eventsphere.eventsphere.checkin.dto.CheckinVerifyResponse;
import com.eventsphere.eventsphere.checkin.dto.TierAttendanceBreakdown;
import com.eventsphere.eventsphere.checkin.dto.VerifyCheckinRequest;
import com.eventsphere.eventsphere.checkin.entity.CheckinLog;
import com.eventsphere.eventsphere.checkin.entity.CheckinResult;
import com.eventsphere.eventsphere.checkin.repository.CheckinLogRepository;
import com.eventsphere.eventsphere.checkin.repository.EventStaffAssignmentRepository;
import com.eventsphere.eventsphere.common.dto.PagedResponse;
import com.eventsphere.eventsphere.common.exception.BadRequestException;
import com.eventsphere.eventsphere.common.exception.ConflictException;
import com.eventsphere.eventsphere.common.exception.ForbiddenException;
import com.eventsphere.eventsphere.common.exception.ResourceNotFoundException;
import com.eventsphere.eventsphere.event.entity.Event;
import com.eventsphere.eventsphere.event.service.EventService;
import com.eventsphere.eventsphere.qr.service.QrCryptoService;
import com.eventsphere.eventsphere.ticket.entity.IssuedTicket;
import com.eventsphere.eventsphere.ticket.entity.IssuedTicketStatus;
import com.eventsphere.eventsphere.ticket.repository.IssuedTicketRepository;
import com.eventsphere.eventsphere.user.entity.User;
import com.eventsphere.eventsphere.user.entity.UserRole;
import com.eventsphere.eventsphere.user.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Atomic QR check-in verification, duplicate/reuse prevention, check-in audit history,
 * and live WebSocket attendance broadcasting.
 */
@Service
public class CheckinService {

    private final IssuedTicketRepository issuedTicketRepository;
    private final EventStaffAssignmentRepository staffAssignmentRepository;
    private final CheckinLogRepository checkinLogRepository;
    private final UserRepository userRepository;
    private final EventService eventService;
    private final QrCryptoService qrCryptoService;
    private final CheckinAuditService auditService;
    private final SimpMessagingTemplate messagingTemplate;

    public CheckinService(
            IssuedTicketRepository issuedTicketRepository,
            EventStaffAssignmentRepository staffAssignmentRepository,
            CheckinLogRepository checkinLogRepository,
            UserRepository userRepository,
            EventService eventService,
            QrCryptoService qrCryptoService,
            CheckinAuditService auditService,
            SimpMessagingTemplate messagingTemplate
    ) {
        this.issuedTicketRepository = issuedTicketRepository;
        this.staffAssignmentRepository = staffAssignmentRepository;
        this.checkinLogRepository = checkinLogRepository;
        this.userRepository = userRepository;
        this.eventService = eventService;
        this.qrCryptoService = qrCryptoService;
        this.auditService = auditService;
        this.messagingTemplate = messagingTemplate;
    }

    @Transactional
    public CheckinVerifyResponse verifyAndCheckIn(
            UUID actorId,
            UserRole actorRole,
            VerifyCheckinRequest request
    ) {
        Instant now = Instant.now();
        Event event = eventService.loadEvent(request.eventId());
        String tokenHash = qrCryptoService.hashPayload(request.qrCode());

        if (!isAuthorizedForEvent(actorId, actorRole, event)) {
            auditService.recordAttempt(
                    event.getId(), actorId, null, tokenHash,
                    CheckinResult.UNAUTHORIZED, "Caller is not assigned to this event", now
            );
            throw new ForbiddenException("You are not authorized to check in attendees for this event");
        }

        if (!qrCryptoService.isValidSignedPayload(request.qrCode())) {
            auditService.recordAttempt(
                    event.getId(), actorId, null, tokenHash,
                    CheckinResult.INVALID, "QR signature verification failed", now
            );
            throw new BadRequestException("Invalid or manipulated QR ticket");
        }

        IssuedTicket ticket = issuedTicketRepository.findByQrTokenHashForUpdate(tokenHash)
                .orElse(null);

        if (ticket == null) {
            auditService.recordAttempt(
                    event.getId(), actorId, null, tokenHash,
                    CheckinResult.INVALID, "Ticket not found for QR code", now
            );
            throw new BadRequestException("Ticket not found");
        }

        if (!ticket.getEvent().getId().equals(event.getId())) {
            auditService.recordAttempt(
                    event.getId(), actorId, ticket.getId(), tokenHash,
                    CheckinResult.WRONG_EVENT, "Ticket belongs to event " + ticket.getEvent().getId(), now
            );
            throw new BadRequestException("Ticket does not belong to this event");
        }

        if (ticket.getStatus() == IssuedTicketStatus.USED) {
            auditService.recordAttempt(
                    event.getId(), actorId, ticket.getId(), tokenHash,
                    CheckinResult.ALREADY_USED, "Ticket already checked in at " + ticket.getCheckedInAt(), now
            );
            throw new ConflictException("Ticket has already been used");
        }
        if (ticket.getStatus() == IssuedTicketStatus.CANCELLED) {
            auditService.recordAttempt(
                    event.getId(), actorId, ticket.getId(), tokenHash,
                    CheckinResult.CANCELLED, "Ticket was cancelled", now
            );
            throw new ConflictException("Ticket has been cancelled");
        }
        if (ticket.getStatus() == IssuedTicketStatus.REFUNDED) {
            auditService.recordAttempt(
                    event.getId(), actorId, ticket.getId(), tokenHash,
                    CheckinResult.REFUNDED, "Ticket was refunded", now
            );
            throw new ConflictException("Ticket has been refunded");
        }

        User staffUser = userRepository.findById(actorId)
                .orElseThrow(() -> new ResourceNotFoundException("Staff user not found"));

        ticket.setStatus(IssuedTicketStatus.USED);
        ticket.setCheckedInAt(now);
        ticket.setCheckedInBy(staffUser);
        issuedTicketRepository.save(ticket);

        auditService.recordAttempt(
                event.getId(), actorId, ticket.getId(), tokenHash,
                CheckinResult.SUCCESS, "Checked in " + ticket.getTicketSerial(), now
        );

        AttendanceStatsResponse updatedStats = computeStats(event.getId());
        messagingTemplate.convertAndSend("/topic/events/" + event.getId() + "/attendance", updatedStats);

        return new CheckinVerifyResponse(
                true,
                CheckinResult.SUCCESS,
                ticket.getTicketSerial(),
                ticket.getTicketType().getName(),
                ticket.getAttendee().getFullName(),
                now,
                "Check-in confirmed"
        );
    }

    @Transactional(readOnly = true)
    public PagedResponse<CheckinLogResponse> getCheckinHistory(
            UUID actorId,
            UserRole actorRole,
            UUID eventId,
            Pageable pageable
    ) {
        Event event = eventService.loadEvent(eventId);
        ensureAuthorized(actorId, actorRole, event);
        Page<CheckinLog> page = checkinLogRepository.findByEventIdOrderByScannedAtDesc(eventId, pageable);
        return PagedResponse.from(page.map(this::toLogResponse));
    }

    @Transactional(readOnly = true)
    public AttendanceStatsResponse getAttendanceStats(UUID actorId, UserRole actorRole, UUID eventId) {
        Event event = eventService.loadEvent(eventId);
        ensureAuthorized(actorId, actorRole, event);
        return computeStats(eventId);
    }

    @Transactional(readOnly = true)
    public AttendanceSheetResponse getAttendanceSheet(UUID actorId, UserRole actorRole, UUID eventId) {
        Event event = eventService.loadEvent(eventId);
        ensureAuthorized(actorId, actorRole, event);

        List<IssuedTicket> tickets = issuedTicketRepository.findByEventIdOrderByIssuedAtAsc(eventId);
        Map<String, long[]> byTier = new LinkedHashMap<>();
        List<AttendanceRecordResponse> records = new ArrayList<>(tickets.size());

        for (IssuedTicket t : tickets) {
            String tierName = t.getTicketType().getName();
            long[] counts = byTier.computeIfAbsent(tierName, ignored -> new long[3]);
            counts[0]++;
            if (t.getStatus() == IssuedTicketStatus.USED) {
                counts[1]++;
            } else if (t.getStatus() == IssuedTicketStatus.VALID) {
                counts[2]++;
            }

            records.add(new AttendanceRecordResponse(
                    t.getId(),
                    t.getTicketSerial(),
                    t.getAttendee().getFullName(),
                    t.getAttendee().getEmail(),
                    tierName,
                    t.getStatus(),
                    t.getIssuedAt(),
                    t.getCheckedInAt(),
                    t.getCheckedInBy() != null ? t.getCheckedInBy().getFullName() : null
            ));
        }

        List<TierAttendanceBreakdown> tierBreakdown = byTier.entrySet().stream().map(e -> {
            long total = e.getValue()[0];
            long used = e.getValue()[1];
            long remaining = e.getValue()[2];
            double rate = total == 0 ? 0.0 : Math.round((used * 10000.0) / total) / 100.0;
            return new TierAttendanceBreakdown(e.getKey(), total, used, remaining, rate);
        }).toList();

        return new AttendanceSheetResponse(
                event.getId(),
                event.getTitle(),
                event.getSlug(),
                event.getTimezone(),
                Instant.now(),
                computeStats(eventId),
                tierBreakdown,
                records
        );
    }

    @Transactional(readOnly = true)
    public AttendanceCsvExport exportAttendanceCsv(UUID actorId, UserRole actorRole, UUID eventId) {
        AttendanceSheetResponse sheet = getAttendanceSheet(actorId, actorRole, eventId);
        StringBuilder csv = new StringBuilder();
        csv.append("Ticket Serial,Attendee Name,Attendee Email,Ticket Tier,Status,Issued At (UTC),Checked In At (UTC),Checked In By\n");
        for (AttendanceRecordResponse r : sheet.records()) {
            csv.append(csvEscape(r.ticketSerial())).append(',')
                    .append(csvEscape(r.attendeeName())).append(',')
                    .append(csvEscape(r.attendeeEmail())).append(',')
                    .append(csvEscape(r.ticketTypeName())).append(',')
                    .append(csvEscape(r.status().name())).append(',')
                    .append(csvEscape(r.issuedAt() != null ? r.issuedAt().toString() : "")).append(',')
                    .append(csvEscape(r.checkedInAt() != null ? r.checkedInAt().toString() : "")).append(',')
                    .append(csvEscape(r.checkedInByName() != null ? r.checkedInByName() : ""))
                    .append('\n');
        }
        return new AttendanceCsvExport(sheet.eventSlug(), csv.toString());
    }

    private String csvEscape(String value) {
        if (value == null) {
            return "\"\"";
        }
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    public record AttendanceCsvExport(String eventSlug, String csvContent) {
    }

    private AttendanceStatsResponse computeStats(UUID eventId) {
        long totalIssued = issuedTicketRepository.countByEventId(eventId);
        long checkedIn = issuedTicketRepository.countByEventIdAndStatus(eventId, IssuedTicketStatus.USED);
        long validRemaining = issuedTicketRepository.countByEventIdAndStatus(eventId, IssuedTicketStatus.VALID);
        double rate = totalIssued == 0 ? 0.0 : Math.round((checkedIn * 10000.0) / totalIssued) / 100.0;
        return new AttendanceStatsResponse(eventId, totalIssued, checkedIn, validRemaining, rate);
    }

    private void ensureAuthorized(UUID actorId, UserRole actorRole, Event event) {
        if (!isAuthorizedForEvent(actorId, actorRole, event)) {
            throw new ForbiddenException("You do not have access to this event's check-in operations");
        }
    }

    private boolean isAuthorizedForEvent(UUID actorId, UserRole actorRole, Event event) {
        if (actorRole == UserRole.SUPER_ADMIN) {
            return true;
        }
        if (actorRole == UserRole.ORGANIZER) {
            return event.getOrganizer().getId().equals(actorId);
        }
        if (actorRole == UserRole.EVENT_STAFF) {
            return staffAssignmentRepository.existsByEventIdAndStaffUserIdAndActiveTrue(event.getId(), actorId);
        }
        return false;
    }

    private CheckinLogResponse toLogResponse(CheckinLog logEntry) {
        return new CheckinLogResponse(
                logEntry.getId(),
                logEntry.getEvent().getId(),
                logEntry.getIssuedTicket() != null ? logEntry.getIssuedTicket().getId() : null,
                logEntry.getIssuedTicket() != null ? logEntry.getIssuedTicket().getTicketSerial() : null,
                logEntry.getStaffUser().getId(),
                logEntry.getStaffUser().getFullName(),
                logEntry.getResult(),
                logEntry.getNotes(),
                logEntry.getScannedAt()
        );
    }
}
