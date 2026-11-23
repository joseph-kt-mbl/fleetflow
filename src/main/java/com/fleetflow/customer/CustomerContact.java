package com.fleetflow.customer;

import com.fleetflow.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** A contact person of a customer (FR-CUS-02). A customer has at most one primary contact. */
@Entity
@Table(name = "customer_contacts")
public class CustomerContact extends BaseEntity {
    @Column(nullable = false) private UUID tenantId;
    @Column(nullable = false) private UUID customerId;
    @Column(nullable = false) private String name;
    private String jobTitle;
    private String email;
    private String phone;
    @Column(name = "is_primary", nullable = false) private boolean primaryContact;
    @Column(nullable = false) private Instant createdAt = Instant.now();
    @Column(nullable = false) private Instant updatedAt = Instant.now();

    protected CustomerContact() {}
    public CustomerContact(UUID tenantId, UUID customerId, String name, String jobTitle, String email,
                           String phone, boolean primaryContact) {
        this.tenantId = tenantId; this.customerId = customerId; this.name = name;
        this.jobTitle = jobTitle; this.email = email; this.phone = phone; this.primaryContact = primaryContact;
    }

    public UUID getTenantId() { return tenantId; }
    public UUID getCustomerId() { return customerId; }
    public String getName() { return name; }
    public void setName(String v) { name = v; touch(); }
    public String getJobTitle() { return jobTitle; }
    public void setJobTitle(String v) { jobTitle = v; touch(); }
    public String getEmail() { return email; }
    public void setEmail(String v) { email = v; touch(); }
    public String getPhone() { return phone; }
    public void setPhone(String v) { phone = v; touch(); }
    public boolean isPrimaryContact() { return primaryContact; }
    public void setPrimaryContact(boolean v) { primaryContact = v; touch(); }
    public Instant getCreatedAt() { return createdAt; }
    private void touch() { updatedAt = Instant.now(); }
}
