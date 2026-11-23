package com.fleetflow.customer;

import com.fleetflow.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** A saved pickup/delivery address of a customer (FR-CUS-03). Archived instead of deleted. */
@Entity
@Table(name = "customer_addresses")
public class CustomerAddress extends BaseEntity {
    @Column(nullable = false) private UUID tenantId;
    @Column(nullable = false) private UUID customerId;
    @Column(nullable = false) private String label;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private AddressPurpose purpose;
    @Column(nullable = false) private String address;
    @Column(nullable = false) private String city;
    @Column(nullable = false) private String country;
    @Column(nullable = false) private boolean active = true;
    @Column(nullable = false) private Instant createdAt = Instant.now();
    @Column(nullable = false) private Instant updatedAt = Instant.now();

    protected CustomerAddress() {}
    public CustomerAddress(UUID tenantId, UUID customerId, String label, AddressPurpose purpose,
                           String address, String city, String country) {
        this.tenantId = tenantId; this.customerId = customerId; this.label = label; this.purpose = purpose;
        this.address = address; this.city = city; this.country = country;
    }

    public UUID getTenantId() { return tenantId; }
    public UUID getCustomerId() { return customerId; }
    public String getLabel() { return label; }
    public void setLabel(String v) { label = v; touch(); }
    public AddressPurpose getPurpose() { return purpose; }
    public void setPurpose(AddressPurpose v) { purpose = v; touch(); }
    public String getAddress() { return address; }
    public void setAddress(String v) { address = v; touch(); }
    public String getCity() { return city; }
    public void setCity(String v) { city = v; touch(); }
    public String getCountry() { return country; }
    public void setCountry(String v) { country = v; touch(); }
    public boolean isActive() { return active; }
    public void setActive(boolean v) { active = v; touch(); }
    public Instant getCreatedAt() { return createdAt; }
    private void touch() { updatedAt = Instant.now(); }
}
