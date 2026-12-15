package com.eventsphere.eventsphere.ticket.entity;

import com.eventsphere.eventsphere.booking.entity.Booking;
import com.eventsphere.eventsphere.booking.entity.BookingItem;
import com.eventsphere.eventsphere.common.entity.BaseEntity;
import com.eventsphere.eventsphere.event.entity.Event;
import com.eventsphere.eventsphere.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * Individual digital ticket issued after booking confirmation with cryptographic QR identity.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
        name = "issued_tickets",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_issued_tickets_serial", columnNames = "ticket_serial"),
                @UniqueConstraint(name = "uq_issued_tickets_token_hash", columnNames = "qr_token_hash"),
                @UniqueConstraint(name = "uq_issued_tickets_qr_payload", columnNames = "qr_payload")
        }
)
public class IssuedTicket extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "booking_id", nullable = false)
    private Booking booking;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "booking_item_id", nullable = false)
    private BookingItem bookingItem;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    private Event event;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ticket_type_id", nullable = false)
    private TicketType ticketType;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "attendee_id", nullable = false)
    private User attendee;

    @Column(name = "ticket_serial", nullable = false, unique = true, length = 40)
    private String ticketSerial;

    @Column(name = "qr_token_hash", nullable = false, unique = true, length = 128)
    private String qrTokenHash;

    @Column(name = "qr_payload", nullable = false, unique = true, length = 512)
    private String qrPayload;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private IssuedTicketStatus status = IssuedTicketStatus.VALID;

    @Column(name = "issued_at", nullable = false)
    private Instant issuedAt;

    @Column(name = "checked_in_at")
    private Instant checkedInAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "checked_in_by")
    private User checkedInBy;
}
