package com.eventsphere.eventsphere.payment.entity;

import com.eventsphere.eventsphere.common.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * Deduplication record for incoming payment webhooks preventing replay attacks.
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
        name = "payment_webhook_events",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_webhook_provider_event",
                columnNames = {"provider", "provider_event_id"}
        )
)
public class PaymentWebhookEvent extends BaseEntity {

    @Enumerated(EnumType.STRING)
    @Column(name = "provider", nullable = false, length = 40)
    private PaymentProviderType provider;

    @Column(name = "provider_event_id", nullable = false, length = 150)
    private String providerEventId;

    @Column(name = "payment_reference", length = 100)
    private String paymentReference;

    @Column(name = "signature_valid", nullable = false)
    private boolean signatureValid;

    @Column(name = "processed", nullable = false)
    private boolean processed = false;

    @Column(name = "received_at", nullable = false)
    private Instant receivedAt;
}
