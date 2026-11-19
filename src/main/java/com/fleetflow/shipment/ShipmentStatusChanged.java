package com.fleetflow.shipment;

import java.util.UUID;

/** Domain event published synchronously (same transaction) whenever a shipment changes status. */
public record ShipmentStatusChanged(UUID tenantId, UUID shipmentId, String reference, ShipmentStatus from,
                                    ShipmentStatus to, UUID actorUserId, UUID customerId, UUID createdBy) {}
