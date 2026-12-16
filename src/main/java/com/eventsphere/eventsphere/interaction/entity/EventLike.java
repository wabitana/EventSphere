package com.eventsphere.eventsphere.interaction.entity;

import com.eventsphere.eventsphere.common.entity.BaseEntity;
import com.eventsphere.eventsphere.event.entity.Event;
import com.eventsphere.eventsphere.user.entity.User;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
        name = "event_likes",
        uniqueConstraints = @UniqueConstraint(name = "uq_event_likes_user_event", columnNames = {"user_id", "event_id"})
)
public class EventLike extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    private Event event;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;
}
