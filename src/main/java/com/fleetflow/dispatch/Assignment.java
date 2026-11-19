package com.fleetflow.dispatch;

import com.fleetflow.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "assignments")
public class Assignment extends BaseEntity {
    /** Statuses that occupy the driver and vehicle. */
    public static final List<AssignmentStatus> ACTIVE =
            List.of(AssignmentStatus.PLANNED, AssignmentStatus.ACCEPTED, AssignmentStatus.IN_PROGRESS);

    @Column(nullable = false) private UUID tenantId;
    @Column(nullable = false) private UUID shipmentId;
    @Column(nullable = false) private UUID driverId;
    @Column(nullable = false) private UUID vehicleId;
    @Column(nullable = false) private Instant plannedStart;
    @Column(nullable = false) private Instant plannedEnd;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private AssignmentStatus status = AssignmentStatus.PLANNED;
    @Column(nullable = false) private UUID assignedBy;
    @Column(nullable = false) private Instant assignedAt = Instant.now();
    private String cancelReason;
    @Column(nullable = false) private Instant updatedAt = Instant.now();

    protected Assignment() {}
    public Assignment(UUID tenantId, UUID shipmentId, UUID driverId, UUID vehicleId, Instant start, Instant end, UUID assignedBy) {
        this.tenantId = tenantId; this.shipmentId = shipmentId; this.driverId = driverId; this.vehicleId = vehicleId;
        this.plannedStart = start; this.plannedEnd = end; this.assignedBy = assignedBy;
    }

    public UUID getTenantId() { return tenantId; }
    public UUID getShipmentId() { return shipmentId; }
    public UUID getDriverId() { return driverId; }
    public UUID getVehicleId() { return vehicleId; }
    public Instant getPlannedStart() { return plannedStart; }
    public Instant getPlannedEnd() { return plannedEnd; }
    public AssignmentStatus getStatus() { return status; }
    public void setStatus(AssignmentStatus s) { status = s; updatedAt = Instant.now(); }
    public UUID getAssignedBy() { return assignedBy; }
    public Instant getAssignedAt() { return assignedAt; }
    public String getCancelReason() { return cancelReason; }

    public boolean isCancellable() { return status == AssignmentStatus.PLANNED || status == AssignmentStatus.ACCEPTED; }

    public void cancel(String reason) {
        status = AssignmentStatus.CANCELLED;
        cancelReason = reason == null ? null : (reason.length() > 500 ? reason.substring(0, 500) : reason);
        updatedAt = Instant.now();
    }
}
