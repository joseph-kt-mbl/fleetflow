package com.fleetflow.customer;

import com.fleetflow.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "customers")
public class Customer extends BaseEntity {
    @Column(nullable = false) private UUID tenantId;
    private UUID userId;
    @Column(nullable = false) private String name;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private CustomerStatus status = CustomerStatus.ACTIVE;
    @Column(nullable = false) private Instant createdAt = Instant.now();
    @Column(nullable = false) private Instant updatedAt = Instant.now();

    protected Customer() {}
    public Customer(UUID tenantId, UUID userId, String name) {
        this.tenantId = tenantId; this.userId = userId; this.name = name;
    }

    public UUID getTenantId() { return tenantId; }
    public UUID getUserId() { return userId; }
    public void setUserId(UUID v) { userId = v; touch(); }
    public String getName() { return name; }
    public void setName(String v) { name = v; touch(); }
    public CustomerStatus getStatus() { return status; }
    public void setStatus(CustomerStatus v) { status = v; touch(); }
    public Instant getCreatedAt() { return createdAt; }
    private void touch() { updatedAt = Instant.now(); }
}
