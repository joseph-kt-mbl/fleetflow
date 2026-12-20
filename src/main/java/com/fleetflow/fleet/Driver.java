package com.fleetflow.fleet;

import com.fleetflow.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "drivers")
public class Driver extends BaseEntity {
    /** Licence numbers starting with this prefix are placeholders created with a driver login. */
    public static final String PROVISIONAL_LICENSE_PREFIX = "PENDING-";

    @Column(nullable = false) private UUID tenantId;
    private UUID userId;
    @Column(nullable = false) private String firstName;
    @Column(nullable = false) private String lastName;
    private String phone;
    private String email;
    @Column(nullable = false) private String licenseNumber;
    @Column(nullable = false) private LocalDate licenseExpiry;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private DriverStatus status = DriverStatus.ACTIVE;
    @Column(nullable = false) private Instant createdAt = Instant.now();
    @Column(nullable = false) private Instant updatedAt = Instant.now();

    protected Driver() {}
    public Driver(UUID tenantId, UUID userId, String firstName, String lastName, String phone, String email,
                  String licenseNumber, LocalDate licenseExpiry) {
        this.tenantId = tenantId; this.userId = userId; this.firstName = firstName; this.lastName = lastName;
        this.phone = phone; this.email = email; this.licenseNumber = licenseNumber; this.licenseExpiry = licenseExpiry;
    }

    public UUID getTenantId() { return tenantId; }
    public UUID getUserId() { return userId; }
    public void setUserId(UUID v) { userId = v; touch(); }
    public String getFirstName() { return firstName; }
    public void setFirstName(String v) { firstName = v; touch(); }
    public String getLastName() { return lastName; }
    public void setLastName(String v) { lastName = v; touch(); }
    public String getPhone() { return phone; }
    public void setPhone(String v) { phone = v; touch(); }
    public String getEmail() { return email; }
    public void setEmail(String v) { email = v; touch(); }
    public String getLicenseNumber() { return licenseNumber; }
    public void setLicenseNumber(String v) { licenseNumber = v; touch(); }
    public boolean hasProvisionalLicense() {
        return licenseNumber != null && licenseNumber.startsWith(PROVISIONAL_LICENSE_PREFIX);
    }
    public LocalDate getLicenseExpiry() { return licenseExpiry; }
    public void setLicenseExpiry(LocalDate v) { licenseExpiry = v; touch(); }
    public DriverStatus getStatus() { return status; }
    public void setStatus(DriverStatus v) { status = v; touch(); }
    public Instant getCreatedAt() { return createdAt; }
    private void touch() { updatedAt = Instant.now(); }
}
