package com.eventsphere.eventsphere.payment.repository;

import com.eventsphere.eventsphere.payment.entity.PaymentProviderType;
import com.eventsphere.eventsphere.payment.entity.PaymentWebhookEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface PaymentWebhookEventRepository extends JpaRepository<PaymentWebhookEvent, UUID> {

    Optional<PaymentWebhookEvent> findByProviderAndProviderEventId(PaymentProviderType provider, String providerEventId);

    boolean existsByProviderAndProviderEventId(PaymentProviderType provider, String providerEventId);
}
