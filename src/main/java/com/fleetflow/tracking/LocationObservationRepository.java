package com.fleetflow.tracking;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LocationObservationRepository extends JpaRepository<LocationObservation, UUID> {
    Optional<LocationObservation> findFirstByTenantIdAndShipmentIdOrderByObservedAtDesc(UUID tenantId, UUID shipmentId);
}
