package com.fleetflow.shipment;

import com.fleetflow.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Append-only record of lifecycle changes. */
@Entity
@Table(name = "shipment_status_history")
public class ShipmentStatusHistory extends BaseEntity {
    @Column(nullable = false) private UUID tenantId;
    @Column(nullable = false) private UUID shipmentId;
    @Enumerated(EnumType.STRING) private ShipmentStatus fromStatus;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private ShipmentStatus toStatus;
    private UUID actorUserId;
    private String note;
    @Column(nullable = false) private Instant changedAt = Instant.now();

    protected ShipmentStatusHistory() {}
    public ShipmentStatusHistory(UUID tenantId, UUID shipmentId, ShipmentStatus from, ShipmentStatus to, UUID actor, String note) {
        this.tenantId = tenantId; this.shipmentId = shipmentId; this.fromStatus = from; this.toStatus = to;
        this.actorUserId = actor;
        this.note = note == null ? null : (note.length() > 500 ? note.substring(0, 500) : note);
    }

    public ShipmentStatus getFromStatus() { return fromStatus; }
    public ShipmentStatus getToStatus() { return toStatus; }
    public UUID getActorUserId() { return actorUserId; }
    public String getNote() { return note; }
    public Instant getChangedAt() { return changedAt; }
}
