package com.fleetflow.identity;

import java.time.Instant;
import java.util.UUID;

import com.fleetflow.common.BaseEntity;
import com.fleetflow.security.Role;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

@Entity
@Table(name = "memberships")
public class Membership extends BaseEntity {
    @Column(nullable = false) private UUID tenantId;
    @Column(nullable = false) private UUID userId;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private Role role;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private MembershipStatus status = MembershipStatus.ACTIVE;
    @Column(nullable = false) private Instant joinedAt = Instant.now();

    protected Membership() {}
    public Membership(UUID tenantId, UUID userId, Role role) {
        this.tenantId = tenantId; this.userId = userId; this.role = role;
    }

    public UUID getTenantId() { return tenantId; }
    public UUID getUserId() { return userId; }
    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }
    public MembershipStatus getStatus() { return status; }
    public void setStatus(MembershipStatus status) { this.status = status; }
}
