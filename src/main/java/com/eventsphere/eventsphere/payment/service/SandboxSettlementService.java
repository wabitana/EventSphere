package com.eventsphere.eventsphere.payment.service;

import com.eventsphere.eventsphere.common.exception.ForbiddenException;
import com.eventsphere.eventsphere.payment.dto.PaymentResponse;
import com.eventsphere.eventsphere.payment.entity.Payment;
import com.eventsphere.eventsphere.payment.entity.PaymentProviderType;
import com.eventsphere.eventsphere.payment.entity.PaymentStatus;
import com.eventsphere.eventsphere.payment.provider.SandboxPaymentProvider;
import com.eventsphere.eventsphere.user.entity.UserRole;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Isolated development/test sandbox checkout settlement service; disabled in production.
 */
@Service
@ConditionalOnProperty(name = "app.payment.sandbox.enabled", havingValue = "true")
public class SandboxSettlementService {

    private final PaymentService paymentService;
    private final SandboxPaymentProvider sandboxPaymentProvider;

    public SandboxSettlementService(
            PaymentService paymentService,
            SandboxPaymentProvider sandboxPaymentProvider
    ) {
        this.paymentService = paymentService;
        this.sandboxPaymentProvider = sandboxPaymentProvider;
    }

    @Transactional
    public PaymentResponse settle(UUID actorId, UserRole actorRole, String paymentReference, boolean succeed) {
        Payment payment = paymentService.loadPaymentForUpdate(paymentReference);
        if (payment.getProvider() != PaymentProviderType.SANDBOX) {
            throw new ForbiddenException("Sandbox settlement is only valid for SANDBOX payments");
        }
        if (actorRole != UserRole.SUPER_ADMIN && !payment.getUser().getId().equals(actorId)) {
            throw new ForbiddenException("You do not have permission to settle this payment");
        }

        sandboxPaymentProvider.recordOutcome(
                payment.getPaymentReference(),
                payment.getProviderReference(),
                succeed ? PaymentStatus.SUCCEEDED : PaymentStatus.FAILED,
                payment.getAmount(),
                payment.getCurrency()
        );
        return paymentService.verifyPayment(actorId, actorRole, paymentReference);
    }
}
