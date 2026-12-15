package com.eventsphere.eventsphere.payment.repository;

import com.eventsphere.eventsphere.payment.entity.Payment;
import com.eventsphere.eventsphere.payment.entity.PaymentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PaymentRepository extends JpaRepository<Payment, UUID> {

    Optional<Payment> findByPaymentReference(String paymentReference);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.paymentReference = :paymentReference")
    Optional<Payment> findByPaymentReferenceForUpdate(String paymentReference);

    Optional<Payment> findByUserIdAndIdempotencyKey(UUID userId, String idempotencyKey);

    Optional<Payment> findTopByBookingIdOrderByCreatedAtDesc(UUID bookingId);

    List<Payment> findByBookingIdOrderByCreatedAtDesc(UUID bookingId);

    Page<Payment> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);

    Page<Payment> findByStatusOrderByCreatedAtDesc(PaymentStatus status, Pageable pageable);

    @Query("select count(p), coalesce(sum(p.amount), 0), coalesce(sum(p.platformFeeAmount), 0), coalesce(sum(p.refundedAmount), 0) " +
           "from Payment p where p.status in :statuses")
    Object[] sumPlatformPaymentMetrics(List<PaymentStatus> statuses);
}
