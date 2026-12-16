package com.eventsphere.eventsphere.enterprise.entity;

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

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
        name = "event_networking_profiles",
        uniqueConstraints = @UniqueConstraint(name = "uq_networking_event_user", columnNames = {"event_id", "user_id"})
)
public class EventNetworkingProfile extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    private Event event;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "headline", nullable = false, length = 160)
    private String headline;

    @Column(name = "company", length = 150)
    private String company;

    @Column(name = "linkedin_url", length = 500)
    private String linkedinUrl;

    @Column(name = "interests", length = 300)
    private String interests;

    @Column(name = "looking_for", length = 120)
    private String lookingFor;

    @Column(name = "visible", nullable = false)
    private boolean visible = true;
}
