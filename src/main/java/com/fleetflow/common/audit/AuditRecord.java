package com.fleetflow.common.audit;

import com.fleetflow.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "audit_records")
public class AuditRecord extends BaseEntity {
    private UUID tenantId;
    private UUID actorUserId;
    @Column(nullable = false) private String action;
    private String targetType;
    private String targetId;
    private String details;
    @Column(nullable = false) private Instant createdAt = Instant.now();

    protected AuditRecord() {}

    public AuditRecord(UUID tenantId, UUID actorUserId, String action, String targetType, String targetId, String details) {
        this.tenantId = tenantId; this.actorUserId = actorUserId; this.action = action;
        this.targetType = targetType; this.targetId = targetId; this.details = details;
    }

    public UUID getTenantId() { return tenantId; }
    public UUID getActorUserId() { return actorUserId; }
    public String getAction() { return action; }
    public String getTargetType() { return targetType; }
    public String getTargetId() { return targetId; }
    public String getDetails() { return details; }
    public Instant getCreatedAt() { return createdAt; }
}
