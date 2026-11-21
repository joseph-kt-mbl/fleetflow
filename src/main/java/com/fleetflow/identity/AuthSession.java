package com.fleetflow.identity;

import com.fleetflow.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** One sign-in on one device/workspace. Its id is the "sid" claim of every access token it issues. */
@Entity
@Table(name = "auth_sessions")
public class AuthSession extends BaseEntity {
    @Column(nullable = false) private UUID userId;
    private UUID tenantId;
    @Column(nullable = false) private Instant createdAt = Instant.now();
    @Column(nullable = false) private Instant expiresAt;
    private Instant revokedAt;

    protected AuthSession() {}
    public AuthSession(UUID userId, UUID tenantId, Instant expiresAt) {
        this.userId = userId; this.tenantId = tenantId; this.expiresAt = expiresAt;
    }

    public UUID getUserId() { return userId; }
    public UUID getTenantId() { return tenantId; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public boolean isActive(Instant now) { return revokedAt == null && expiresAt.isAfter(now); }
    public void revoke(Instant now) { if (revokedAt == null) revokedAt = now; }
}
