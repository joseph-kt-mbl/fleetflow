package com.fleetflow.identity;

import com.fleetflow.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "password_reset_tokens")
public class PasswordResetToken extends BaseEntity {
    @Column(nullable = false) private UUID userId;
    @Column(nullable = false, unique = true) private String tokenHash;
    @Column(nullable = false) private Instant expiresAt;
    private Instant usedAt;
    @Column(nullable = false) private Instant createdAt = Instant.now();

    protected PasswordResetToken() {}
    public PasswordResetToken(UUID userId, String tokenHash, Instant expiresAt) {
        this.userId = userId; this.tokenHash = tokenHash; this.expiresAt = expiresAt;
    }

    public UUID getUserId() { return userId; }
    public Instant getCreatedAt() { return createdAt; }
    public boolean isUsable() { return usedAt == null && expiresAt.isAfter(Instant.now()); }
    public void markUsed() { if (usedAt == null) usedAt = Instant.now(); }
}
