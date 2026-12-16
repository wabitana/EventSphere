package com.eventsphere.eventsphere.chat.repository;

import com.eventsphere.eventsphere.chat.entity.ChatMessage;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, UUID> {

    Page<ChatMessage> findByConversationIdOrderByCreatedAtAsc(UUID conversationId, Pageable pageable);

    @Modifying(clearAutomatically = true)
    @Query("""
            UPDATE ChatMessage m
            SET m.read = true, m.readAt = :readAt
            WHERE m.conversation.id = :conversationId
              AND m.sender.id <> :readerId
              AND m.read = false
            """)
    int markConversationRead(
            @Param("conversationId") UUID conversationId,
            @Param("readerId") UUID readerId,
            @Param("readAt") Instant readAt
    );

    @Query("""
            SELECT m.conversation.id, COUNT(m)
            FROM ChatMessage m
            WHERE m.conversation.id IN :conversationIds
              AND m.sender.id <> :userId
              AND m.read = false
            GROUP BY m.conversation.id
            """)
    List<Object[]> countUnreadByConversationIds(
            @Param("conversationIds") Collection<UUID> conversationIds,
            @Param("userId") UUID userId
    );

    @Query("""
            SELECT COUNT(m)
            FROM ChatMessage m
            WHERE (m.conversation.organizer.id = :userId OR m.conversation.participant.id = :userId)
              AND m.sender.id <> :userId
              AND m.read = false
            """)
    long countTotalUnreadForUser(@Param("userId") UUID userId);

    @Query("""
            SELECT COUNT(DISTINCT m.conversation.id)
            FROM ChatMessage m
            WHERE (m.conversation.organizer.id = :userId OR m.conversation.participant.id = :userId)
              AND m.sender.id <> :userId
              AND m.read = false
            """)
    long countUnreadConversationsForUser(@Param("userId") UUID userId);
}
