package com.fleetflow.shipment;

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
@Table(name = "shipments")
public class Shipment extends BaseEntity {
    @Column(nullable = false) private UUID tenantId;
    @Column(nullable = false) private String reference;
    @Column(nullable = false) private UUID customerId;
    @Column(nullable = false) private String pickupAddress;
    @Column(nullable = false) private String pickupCity;
    @Column(nullable = false) private String pickupCountry;
    /** Saved address this pickup was copied from (optional, logical link; the text above is the snapshot). */
    private UUID pickupAddressId;
    @Column(nullable = false) private String destinationAddress;
    @Column(nullable = false) private String destinationCity;
    @Column(nullable = false) private String destinationCountry;
    private UUID destinationAddressId;
    @Column(nullable = false) private String cargoDescription;
    private BigDecimal weightKg;
    private BigDecimal volume;
    @Column(nullable = false) private Instant requestedPickupAt;
    @Column(nullable = false) private Instant requestedDeliveryBy;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private ShipmentStatus status = ShipmentStatus.DRAFT;
    @Column(nullable = false) private UUID createdBy;
    @Column(nullable = false) private Instant createdAt = Instant.now();
    @Column(nullable = false) private Instant updatedAt = Instant.now();
    private Instant deliveredAt;

    protected Shipment() {}
    public Shipment(UUID tenantId, String reference, UUID customerId, UUID createdBy) {
        this.tenantId = tenantId; this.reference = reference; this.customerId = customerId; this.createdBy = createdBy;
    }

    public UUID getTenantId() { return tenantId; }
    public String getReference() { return reference; }
    public UUID getCustomerId() { return customerId; }
    public String getPickupAddress() { return pickupAddress; }
    public UUID getPickupAddressId() { return pickupAddressId; }
    public void setPickupAddressId(UUID v) { pickupAddressId = v; touch(); }
    public UUID getDestinationAddressId() { return destinationAddressId; }
    public void setDestinationAddressId(UUID v) { destinationAddressId = v; touch(); }
    public String getPickupCity() { return pickupCity; }
    public String getPickupCountry() { return pickupCountry; }
    public String getDestinationAddress() { return destinationAddress; }
    public String getDestinationCity() { return destinationCity; }
    public String getDestinationCountry() { return destinationCountry; }
    public String getCargoDescription() { return cargoDescription; }
    public void setCargoDescription(String v) { cargoDescription = v; touch(); }
    public BigDecimal getWeightKg() { return weightKg; }
    public void setWeightKg(BigDecimal v) { weightKg = v; touch(); }
    public BigDecimal getVolume() { return volume; }
    public void setVolume(BigDecimal v) { volume = v; touch(); }
    public Instant getRequestedPickupAt() { return requestedPickupAt; }
    public void setRequestedPickupAt(Instant v) { requestedPickupAt = v; touch(); }
    public Instant getRequestedDeliveryBy() { return requestedDeliveryBy; }
    public void setRequestedDeliveryBy(Instant v) { requestedDeliveryBy = v; touch(); }
    public ShipmentStatus getStatus() { return status; }
    public void setStatus(ShipmentStatus v) { status = v; touch(); }
    public UUID getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Instant getDeliveredAt() { return deliveredAt; }
    public void setDeliveredAt(Instant v) { deliveredAt = v; }

    public void setPickup(String address, String city, String country) {
        pickupAddress = address; pickupCity = city; pickupCountry = country; touch();
    }
    public void setDestination(String address, String city, String country) {
        destinationAddress = address; destinationCity = city; destinationCountry = country; touch();
    }
    private void touch() { updatedAt = Instant.now(); }
}
