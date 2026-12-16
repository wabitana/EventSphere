package com.eventsphere.eventsphere.analytics.controller;

import com.eventsphere.eventsphere.booking.entity.Booking;
import com.eventsphere.eventsphere.booking.repository.BookingRepository;
import com.eventsphere.eventsphere.checkin.entity.CheckinLog;
import com.eventsphere.eventsphere.checkin.repository.CheckinLogRepository;
import com.eventsphere.eventsphere.common.dto.ApiResponse;
import com.eventsphere.eventsphere.event.entity.Event;
import com.eventsphere.eventsphere.event.repository.EventRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/activity")
@PreAuthorize("hasRole('SUPER_ADMIN')")
@Tag(name = "Admin Activity", description = "Platform-wide recent audit & activity stream")
public class AdminActivityController {

    private final BookingRepository bookingRepository;
    private final CheckinLogRepository checkinLogRepository;
    private final EventRepository eventRepository;

    public AdminActivityController(
            BookingRepository bookingRepository,
            CheckinLogRepository checkinLogRepository,
            EventRepository eventRepository
    ) {
        this.bookingRepository = bookingRepository;
        this.checkinLogRepository = checkinLogRepository;
        this.eventRepository = eventRepository;
    }

    @GetMapping
    @Transactional(readOnly = true)
    @Operation(summary = "Get recent bookings, QR check-in scans, and event activity across the platform")
    public ResponseEntity<ApiResponse<List<PlatformActivityItem>>> recentActivity() {
        List<PlatformActivityItem> items = new ArrayList<>();

        for (Booking b : bookingRepository.findAll(PageRequest.of(0, 8, Sort.by(Sort.Direction.DESC, "createdAt")))) {
            items.add(new PlatformActivityItem(
                    "BOOKING",
                    "Booking " + b.getBookingReference() + " (" + b.getStatus() + ")",
                    b.getAttendee().getFullName() + " • " + b.getEvent().getTitle() + " (" + b.getGrossAmount() + " " + b.getCurrency() + ")",
                    b.getCreatedAt()
            ));
        }

        for (CheckinLog log : checkinLogRepository.findAll(PageRequest.of(0, 8, Sort.by(Sort.Direction.DESC, "scannedAt")))) {
            items.add(new PlatformActivityItem(
                    "CHECKIN",
                    "QR Scan (" + log.getResult() + ")",
                    log.getEvent().getTitle() + " • " + (log.getNotes() != null ? log.getNotes() : ""),
                    log.getScannedAt()
            ));
        }

        for (Event e : eventRepository.findAll(PageRequest.of(0, 8, Sort.by(Sort.Direction.DESC, "createdAt")))) {
            items.add(new PlatformActivityItem(
                    "EVENT",
                    "Event: " + e.getTitle() + " (" + e.getStatus() + ")",
                    "Organizer: " + e.getOrganizer().getFullName(),
                    e.getCreatedAt()
            ));
        }

        items.sort(Comparator.comparing(PlatformActivityItem::timestamp, Comparator.nullsLast(Comparator.reverseOrder())));
        if (items.size() > 20) {
            items = items.subList(0, 20);
        }

        return ResponseEntity.ok(ApiResponse.ok(items));
    }

    public record PlatformActivityItem(
            String category,
            String title,
            String detail,
            Instant timestamp
    ) {
    }
}
