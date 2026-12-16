package com.eventsphere.eventsphere.enterprise.repository;

import com.eventsphere.eventsphere.enterprise.entity.EventPollOption;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface EventPollOptionRepository extends JpaRepository<EventPollOption, UUID> {

    List<EventPollOption> findByPollIdInOrderBySortOrderAscCreatedAtAsc(Collection<UUID> pollIds);

    Optional<EventPollOption> findByIdAndPollId(UUID id, UUID pollId);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE EventPollOption o SET o.votesCount = o.votesCount + 1 WHERE o.id = :optionId")
    int incrementVote(@Param("optionId") UUID optionId);

    @Modifying(clearAutomatically = true)
    @Query("UPDATE EventPollOption o SET o.votesCount = CASE WHEN o.votesCount > 0 THEN o.votesCount - 1 ELSE 0 END WHERE o.id = :optionId")
    int decrementVote(@Param("optionId") UUID optionId);
}
