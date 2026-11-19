package com.fleetflow.identity;

import com.fleetflow.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "tenants")
public class Tenant extends BaseEntity {
    @Column(nullable = false) private String name;
    private String contactEmail;
    private String contactPhone;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private TenantStatus status = TenantStatus.ACTIVE;
    @Column(nullable = false) private Instant createdAt = Instant.now();
    @Column(nullable = false) private Instant updatedAt = Instant.now();

    protected Tenant() {}
    public Tenant(String name, String contactEmail, String contactPhone) {
        this.name = name; this.contactEmail = contactEmail; this.contactPhone = contactPhone;
    }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; this.updatedAt = Instant.now(); }
    public String getContactEmail() { return contactEmail; }
    public void setContactEmail(String v) { this.contactEmail = v; this.updatedAt = Instant.now(); }
    public String getContactPhone() { return contactPhone; }
    public void setContactPhone(String v) { this.contactPhone = v; this.updatedAt = Instant.now(); }
    public TenantStatus getStatus() { return status; }
    public void setStatus(TenantStatus status) { this.status = status; this.updatedAt = Instant.now(); }
    public Instant getCreatedAt() { return createdAt; }
}
