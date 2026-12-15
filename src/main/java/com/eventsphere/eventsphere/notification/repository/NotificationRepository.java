package com.eventsphere.eventsphere.notification.repository;

import com.eventsphere.eventsphere.notification.entity.Notification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.UUID;

public interface NotificationRepository extends JpaRepository<Notification, UUID> {

    Page<Notification> findByUserIdOrderByCreatedAtDesc(UUID userId, Pageable pageable);

    long countByUserIdAndReadFalse(UUID userId);

    boolean existsByUserIdAndNotificationTypeAndReferenceId(UUID userId, String notificationType, UUID referenceId);

    @Modifying
    @Query("update Notification n set n.read = true, n.readAt = :readAt where n.user.id = :userId and n.read = false")
    int markAllReadForUser(UUID userId, Instant readAt);
}
