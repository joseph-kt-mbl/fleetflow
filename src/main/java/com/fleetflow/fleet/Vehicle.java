package com.fleetflow.fleet;

import com.fleetflow.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "vehicles")
public class Vehicle extends BaseEntity {
    @Column(nullable = false) private UUID tenantId;
    @Column(nullable = false) private String registrationNumber;
    @Column(nullable = false) private String make;
    @Column(nullable = false) private String model;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private VehicleType type;
    private BigDecimal capacityKg;
    private BigDecimal capacityVolume;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private VehicleStatus status = VehicleStatus.AVAILABLE;
    @Column(nullable = false) private Instant createdAt = Instant.now();
    @Column(nullable = false) private Instant updatedAt = Instant.now();

    protected Vehicle() {}
    public Vehicle(UUID tenantId, String registrationNumber, String make, String model, VehicleType type,
                   BigDecimal capacityKg, BigDecimal capacityVolume) {
        this.tenantId = tenantId; this.registrationNumber = registrationNumber; this.make = make;
        this.model = model; this.type = type; this.capacityKg = capacityKg; this.capacityVolume = capacityVolume;
    }

    public UUID getTenantId() { return tenantId; }
    public String getRegistrationNumber() { return registrationNumber; }
    public String getMake() { return make; }
    public void setMake(String v) { make = v; touch(); }
    public String getModel() { return model; }
    public void setModel(String v) { model = v; touch(); }
    public VehicleType getType() { return type; }
    public void setType(VehicleType v) { type = v; touch(); }
    public BigDecimal getCapacityKg() { return capacityKg; }
    public void setCapacityKg(BigDecimal v) { capacityKg = v; touch(); }
    public BigDecimal getCapacityVolume() { return capacityVolume; }
    public void setCapacityVolume(BigDecimal v) { capacityVolume = v; touch(); }
    public VehicleStatus getStatus() { return status; }
    public void setStatus(VehicleStatus v) { status = v; touch(); }
    public Instant getCreatedAt() { return createdAt; }
    private void touch() { updatedAt = Instant.now(); }
}
