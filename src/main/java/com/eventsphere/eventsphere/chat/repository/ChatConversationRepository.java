package com.eventsphere.eventsphere.chat.repository;

import com.eventsphere.eventsphere.chat.entity.ChatConversation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface ChatConversationRepository extends JpaRepository<ChatConversation, UUID> {

    Optional<ChatConversation> findByOrganizerIdAndParticipantId(UUID organizerId, UUID participantId);

    @Query("""
            SELECT c FROM ChatConversation c
            WHERE c.organizer.id = :userId OR c.participant.id = :userId
            ORDER BY c.lastMessageAt DESC
            """)
    Page<ChatConversation> findAllForUser(@Param("userId") UUID userId, Pageable pageable);
}
