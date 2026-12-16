package com.eventsphere.eventsphere.audit.service;

import com.eventsphere.eventsphere.audit.dto.AuditLogResponse;
import com.eventsphere.eventsphere.audit.entity.AuditLog;
import com.eventsphere.eventsphere.audit.repository.AuditLogRepository;
import com.eventsphere.eventsphere.common.dto.PagedResponse;
import com.eventsphere.eventsphere.user.entity.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

@Service
public class AuditLogService {

    private final AuditLogRepository auditLogRepository;

    public AuditLogService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @Transactional
    public void record(
            User actor,
            String action,
            String resourceType,
            String resourceId,
            String summary,
            String ipAddress
    ) {
        AuditLog log = new AuditLog();
        log.setActor(actor);
        log.setActorEmail(actor != null ? actor.getEmail() : "system@eventsphere.local");
        log.setActorRole(actor != null ? actor.getRole().name() : "SYSTEM");
        log.setAction(action);
        log.setResourceType(resourceType);
        log.setResourceId(resourceId);
        log.setSummary(summary.length() > 500 ? summary.substring(0, 497) + "..." : summary);
        log.setIpAddress(ipAddress);
        auditLogRepository.save(log);
    }

    @Transactional(readOnly = true)
    public PagedResponse<AuditLogResponse> search(String action, String q, Pageable pageable) {
        String normalizedAction = (action == null || action.isBlank()) ? null : action.trim().toUpperCase(Locale.ROOT);
        String pattern = (q == null || q.isBlank()) ? null : "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
        Page<AuditLog> page = auditLogRepository.searchLogs(normalizedAction, pattern, pageable);
        return PagedResponse.from(page.map(this::toResponse));
    }

    private AuditLogResponse toResponse(AuditLog a) {
        return new AuditLogResponse(
                a.getId(),
                a.getActor() != null ? a.getActor().getId() : null,
                a.getActorEmail(),
                a.getActorRole(),
                a.getAction(),
                a.getResourceType(),
                a.getResourceId(),
                a.getSummary(),
                a.getIpAddress(),
                a.getCreatedAt()
        );
    }
}
