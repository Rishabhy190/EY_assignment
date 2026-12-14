package com.hybridtrack.common.audit;

import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Writes audit entries inside the caller's transaction, so an audited change and its audit record
 * are committed (or rolled back) together.
 */
@Service
public class AuditService {

    private final AuditLogRepository repository;
    private final Clock clock;

    public AuditService(AuditLogRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Transactional
    public void record(UUID actorId, String action, String targetType, Object targetId, String detail) {
        repository.save(new AuditLog(actorId, action, targetType,
                targetId == null ? null : targetId.toString(), truncate(detail), clock.instant()));
    }

    private static String truncate(String detail) {
        return detail == null || detail.length() <= 1000 ? detail : detail.substring(0, 1000);
    }
}
