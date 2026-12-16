package com.eventsphere.eventsphere.notification.repository;

import com.eventsphere.eventsphere.notification.entity.EmailBroadcast;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface EmailBroadcastRepository extends JpaRepository<EmailBroadcast, UUID> {

    Page<EmailBroadcast> findBySenderIdOrderByCreatedAtDesc(UUID senderId, Pageable pageable);

    Page<EmailBroadcast> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
