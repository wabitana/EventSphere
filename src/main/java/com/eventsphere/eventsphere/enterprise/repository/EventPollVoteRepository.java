package com.eventsphere.eventsphere.enterprise.repository;

import com.eventsphere.eventsphere.enterprise.entity.EventPollVote;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EventPollVoteRepository extends JpaRepository<EventPollVote, UUID> {

    Optional<EventPollVote> findByPollIdAndUserId(UUID pollId, UUID userId);

    List<EventPollVote> findByPollIdInAndUserId(Collection<UUID> pollIds, UUID userId);
}
