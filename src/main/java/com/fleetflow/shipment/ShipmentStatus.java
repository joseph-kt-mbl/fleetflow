package com.fleetflow.shipment;

import java.util.EnumSet;
import java.util.Set;

/** Explicit shipment lifecycle state machine. */
public enum ShipmentStatus {
    DRAFT, PENDING_DISPATCH, ASSIGNED, PICKED_UP, IN_TRANSIT, DELIVERED, CANCELLED, DELIVERY_FAILED, ON_HOLD;

    private Set<ShipmentStatus> allowedNext() {
        return switch (this) {
            case DRAFT -> EnumSet.of(PENDING_DISPATCH, CANCELLED);
            case PENDING_DISPATCH -> EnumSet.of(ASSIGNED, ON_HOLD, CANCELLED);
            case ASSIGNED -> EnumSet.of(PICKED_UP, PENDING_DISPATCH, CANCELLED);
            case PICKED_UP -> EnumSet.of(IN_TRANSIT, DELIVERY_FAILED);
            case IN_TRANSIT -> EnumSet.of(DELIVERED, DELIVERY_FAILED);
            case ON_HOLD -> EnumSet.of(PENDING_DISPATCH, CANCELLED);
            case DELIVERY_FAILED -> EnumSet.of(PENDING_DISPATCH, CANCELLED);
            case DELIVERED, CANCELLED -> EnumSet.noneOf(ShipmentStatus.class);
        };
    }

    public boolean canTransitionTo(ShipmentStatus next) { return allowedNext().contains(next); }

    /** Details may be edited only before the shipment is physically in progress. */
    public boolean isEditable() { return this == DRAFT || this == PENDING_DISPATCH || this == ON_HOLD; }
}
