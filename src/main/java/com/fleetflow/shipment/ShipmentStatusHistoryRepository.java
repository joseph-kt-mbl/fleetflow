package com.fleetflow.shipment;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShipmentStatusHistoryRepository extends JpaRepository<ShipmentStatusHistory, UUID> {
    List<ShipmentStatusHistory> findByTenantIdAndShipmentIdOrderByChangedAtAsc(UUID tenantId, UUID shipmentId);
}
