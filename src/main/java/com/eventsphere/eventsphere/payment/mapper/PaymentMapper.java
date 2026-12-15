package com.eventsphere.eventsphere.payment.mapper;

import com.eventsphere.eventsphere.payment.dto.PaymentResponse;
import com.eventsphere.eventsphere.payment.dto.PaymentTransactionResponse;
import com.eventsphere.eventsphere.payment.entity.Payment;
import com.eventsphere.eventsphere.payment.entity.PaymentTransaction;
import org.springframework.stereotype.Component;

@Component
public class PaymentMapper {

    public PaymentResponse toResponse(Payment payment) {
        return new PaymentResponse(
                payment.getId(),
                payment.getBooking().getId(),
                payment.getBooking().getBookingReference(),
                payment.getUser().getId(),
                payment.getProvider(),
                payment.getPaymentReference(),
                payment.getProviderReference(),
                payment.getCheckoutUrl(),
                payment.getAmount(),
                payment.getPlatformFeeAmount(),
                payment.getRefundedAmount(),
                payment.getCurrency(),
                payment.getStatus(),
                payment.getPaidAt(),
                payment.getFailureReason(),
                payment.getCreatedAt()
        );
    }

    public PaymentTransactionResponse toTransactionResponse(PaymentTransaction tx) {
        return new PaymentTransactionResponse(
                tx.getId(),
                tx.getPayment().getId(),
                tx.getTransactionType(),
                tx.getStatus(),
                tx.getAmount(),
                tx.getCurrency(),
                tx.getProviderReference(),
                tx.getGatewayMessage(),
                tx.getCreatedAt()
        );
    }
}
