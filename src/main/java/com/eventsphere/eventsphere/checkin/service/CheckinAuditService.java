package com.eventsphere.eventsphere.checkin.service;

import com.eventsphere.eventsphere.checkin.entity.CheckinLog;
import com.eventsphere.eventsphere.checkin.entity.CheckinResult;
import com.eventsphere.eventsphere.checkin.repository.CheckinLogRepository;
import com.eventsphere.eventsphere.event.repository.EventRepository;
import com.eventsphere.eventsphere.ticket.repository.IssuedTicketRepository;
import com.eventsphere.eventsphere.user.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

/**
 * Persists immutable check-in audit logs in independent transactions so rejected scans
 * (duplicate, invalid, wrong-event, unauthorized) are always recorded.
 */
@Service
public class CheckinAuditService {

    private final CheckinLogRepository checkinLogRepository;
    private final EventRepository eventRepository;
    private final UserRepository userRepository;
    private final IssuedTicketRepository issuedTicketRepository;

    public CheckinAuditService(
            CheckinLogRepository checkinLogRepository,
            EventRepository eventRepository,
            UserRepository userRepository,
            IssuedTicketRepository issuedTicketRepository
    ) {
        this.checkinLogRepository = checkinLogRepository;
        this.eventRepository = eventRepository;
        this.userRepository = userRepository;
        this.issuedTicketRepository = issuedTicketRepository;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordAttempt(
            UUID eventId,
            UUID staffUserId,
            UUID issuedTicketId,
            String scannedTokenHash,
            CheckinResult result,
            String notes,
            Instant scannedAt
    ) {
        CheckinLog logEntry = new CheckinLog();
        logEntry.setEvent(eventRepository.getReferenceById(eventId));
        logEntry.setStaffUser(userRepository.getReferenceById(staffUserId));
        if (issuedTicketId != null) {
            logEntry.setIssuedTicket(issuedTicketRepository.getReferenceById(issuedTicketId));
        }
        logEntry.setScannedTokenHash(scannedTokenHash);
        logEntry.setResult(result);
        logEntry.setNotes(notes);
        logEntry.setScannedAt(scannedAt);
        checkinLogRepository.save(logEntry);
    }
}
