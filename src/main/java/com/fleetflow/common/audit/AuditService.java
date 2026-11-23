package com.fleetflow.common.audit;

import java.util.UUID;
import org.springframework.stereotype.Service;

/** Append-only audit trail. Participates in the caller's transaction. */
@Service
public class AuditService {
    private final AuditRepository repo;

    public AuditService(AuditRepository repo) { this.repo = repo; }

    public void record(UUID tenantId, UUID actor, String action, String targetType, Object targetId, String details) {
        String d = details == null ? null : (details.length() > 500 ? details.substring(0, 500) : details);
        repo.save(new AuditRecord(tenantId, actor, action, targetType, targetId == null ? null : targetId.toString(), d));
    }
}
