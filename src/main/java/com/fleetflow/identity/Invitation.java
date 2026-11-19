package com.fleetflow.identity;

import com.fleetflow.common.BaseEntity;
import com.fleetflow.security.Role;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "invitations")
public class Invitation extends BaseEntity {
    @Column(nullable = false) private UUID tenantId;
    @Column(nullable = false) private String email;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Role role;
    @Column(nullable = false, unique = true) private String tokenHash;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private InvitationStatus status = InvitationStatus.PENDING;
    @Column(nullable = false) private Instant expiresAt;
    @Column(nullable = false) private UUID invitedBy;
    @Column(nullable = false) private Instant createdAt = Instant.now();

    protected Invitation() {}
    public Invitation(UUID tenantId, String email, Role role, String tokenHash, Instant expiresAt, UUID invitedBy) {
        this.tenantId = tenantId; this.email = email; this.role = role;
        this.tokenHash = tokenHash; this.expiresAt = expiresAt; this.invitedBy = invitedBy;
    }

    public UUID getTenantId() { return tenantId; }
    public String getEmail() { return email; }
    public Role getRole() { return role; }
    public InvitationStatus getStatus() { return status; }
    public void setStatus(InvitationStatus status) { this.status = status; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getCreatedAt() { return createdAt; }
    public boolean isUsable() { return status == InvitationStatus.PENDING && expiresAt.isAfter(Instant.now()); }
}
