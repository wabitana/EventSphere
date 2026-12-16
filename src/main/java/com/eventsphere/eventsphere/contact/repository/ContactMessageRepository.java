package com.eventsphere.eventsphere.contact.repository;

import com.eventsphere.eventsphere.contact.entity.ContactMessage;
import com.eventsphere.eventsphere.contact.entity.ContactMessageStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ContactMessageRepository extends JpaRepository<ContactMessage, UUID> {

    Page<ContactMessage> findAllByOrderByCreatedAtDesc(Pageable pageable);

    Page<ContactMessage> findByStatusOrderByCreatedAtDesc(ContactMessageStatus status, Pageable pageable);

    List<ContactMessage> findByUserIdOrderByCreatedAtDesc(UUID userId);
}
