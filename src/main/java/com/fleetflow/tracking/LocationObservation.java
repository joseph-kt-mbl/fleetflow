package com.fleetflow.tracking;

import java.time.Instant;
import java.util.UUID;

import com.fleetflow.common.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

@Entity
@Table(name = "location_observations")
public class LocationObservation extends BaseEntity {
    @Column(nullable = false) private UUID tenantId;
    @Column(nullable = false) private UUID shipmentId;
    private UUID vehicleId;
    @Column(nullable = false) private double latitude;
    @Column(nullable = false) private double longitude;
    @Column(name = "accuracy_m")
    private Double accuracyM;
    @Column(nullable = false) private String source;
    @Column(nullable = false) private Instant observedAt;
    @Column(nullable = false) private Instant recordedAt = Instant.now();

    protected LocationObservation() {}
    public LocationObservation(UUID tenantId, UUID shipmentId, UUID vehicleId, double latitude, double longitude,
                               Double accuracyM, String source, Instant observedAt) {
        this.tenantId = tenantId; this.shipmentId = shipmentId; this.vehicleId = vehicleId;
        this.latitude = latitude; this.longitude = longitude; this.accuracyM = accuracyM;
        this.source = source; this.observedAt = observedAt;
    }

    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
    public Instant getObservedAt() { return observedAt; }
}
