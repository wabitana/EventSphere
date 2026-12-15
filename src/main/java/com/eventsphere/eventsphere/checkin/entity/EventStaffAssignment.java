package com.eventsphere.eventsphere.checkin.entity;

import com.eventsphere.eventsphere.common.entity.BaseEntity;
import com.eventsphere.eventsphere.event.entity.Event;
import com.eventsphere.eventsphere.user.entity.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Assignment binding an {@code EVENT_STAFF} user to a specific event managed by an organizer.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
        name = "event_staff_assignments",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_event_staff_assignment",
                columnNames = {"event_id", "staff_user_id"}
        )
)
public class EventStaffAssignment extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    private Event event;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "staff_user_id", nullable = false)
    private User staffUser;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "assigned_by", nullable = false)
    private User assignedBy;

    @Column(name = "active", nullable = false)
    private boolean active = true;
}
