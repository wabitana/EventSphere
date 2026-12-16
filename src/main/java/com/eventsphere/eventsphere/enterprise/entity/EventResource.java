package com.eventsphere.eventsphere.enterprise.entity;

import com.eventsphere.eventsphere.common.entity.BaseEntity;
import com.eventsphere.eventsphere.event.entity.Event;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "event_resources")
public class EventResource extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "event_id", nullable = false)
    private Event event;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "description", length = 500)
    private String description;

    @Column(name = "resource_type", nullable = false, length = 40)
    private String resourceType = "SLIDES";

    @Column(name = "resource_url", nullable = false, length = 500)
    private String resourceUrl;

    @Column(name = "attendee_only", nullable = false)
    private boolean attendeeOnly = false;
}
