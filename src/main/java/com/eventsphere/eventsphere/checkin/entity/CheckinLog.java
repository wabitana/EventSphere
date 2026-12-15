package com.eventsphere.eventsphere.checkin.entity;

import com.eventsphere.eventsphere.common.entity.BaseEntity;
import com.eventsphere.eventsphere.event.entity.Event;
import com.eventsphere.eventsphere.ticket.entity.IssuedTicket;
import com.eventsphere.eventsphere.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * Immutable audit record of every QR scan / check-in verification attempt.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "checkin_logs")
public class CheckinLog extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "issued_ticket_id")
    private IssuedTicket issuedTicket;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    private Event event;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "staff_user_id", nullable = false)
    private User staffUser;

    @Column(name = "scanned_token_hash", nullable = false, length = 128)
    private String scannedTokenHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "result", nullable = false, length = 40)
    private CheckinResult result;

    @Column(name = "notes", length = 500)
    private String notes;

    @Column(name = "scanned_at", nullable = false)
    private Instant scannedAt;
}
