package com.eventsphere.eventsphere.checkin.repository;

import com.eventsphere.eventsphere.checkin.entity.CheckinLog;
import com.eventsphere.eventsphere.checkin.entity.CheckinResult;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface CheckinLogRepository extends JpaRepository<CheckinLog, UUID> {

    Page<CheckinLog> findByEventIdOrderByScannedAtDesc(UUID eventId, Pageable pageable);

    Page<CheckinLog> findByStaffUserIdOrderByScannedAtDesc(UUID staffUserId, Pageable pageable);

    long countByEventIdAndResult(UUID eventId, CheckinResult result);
}
