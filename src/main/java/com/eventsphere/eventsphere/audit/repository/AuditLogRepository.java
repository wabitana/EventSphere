package com.eventsphere.eventsphere.audit.repository;

import com.eventsphere.eventsphere.audit.entity.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuditLogRepository extends JpaRepository<AuditLog, java.util.UUID> {

    @Query("""
            SELECT a FROM AuditLog a
            WHERE (:action IS NULL OR a.action = :action)
              AND (:q IS NULL OR LOWER(a.actorEmail) LIKE :q OR LOWER(a.summary) LIKE :q OR LOWER(a.resourceType) LIKE :q)
            ORDER BY a.createdAt DESC
            """)
    Page<AuditLog> searchLogs(
            @Param("action") String action,
            @Param("q") String q,
            Pageable pageable
    );
}
