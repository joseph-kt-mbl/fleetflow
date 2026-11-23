package com.fleetflow.tracking;

import com.fleetflow.common.audit.AuditService;
import com.fleetflow.common.Errors;
import com.fleetflow.dispatch.Assignment;
import com.fleetflow.dispatch.DispatchService;
import com.fleetflow.fleet.Driver;
import com.fleetflow.security.CurrentUser;
import com.fleetflow.security.Role;
import com.fleetflow.shipment.Shipment;
import com.fleetflow.shipment.ShipmentService;
import com.fleetflow.shipment.ShipmentStatus;
import com.fleetflow.shipment.ShipmentStatusHistoryRepository;
import com.fleetflow.tracking.TrackingDtos.HistoryEntry;
import com.fleetflow.tracking.TrackingDtos.LocationRequest;
import com.fleetflow.tracking.TrackingDtos.LocationView;
import com.fleetflow.tracking.TrackingDtos.StatusUpdateRequest;
import com.fleetflow.tracking.TrackingDtos.TrackingResponse;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TrackingService {
    private static final Set<ShipmentStatus> DRIVER_STATUSES = Set.of(
            ShipmentStatus.PICKED_UP, ShipmentStatus.IN_TRANSIT, ShipmentStatus.DELIVERED, ShipmentStatus.DELIVERY_FAILED);
    private static final Set<ShipmentStatus> TRACKABLE = Set.of(ShipmentStatus.PICKED_UP, ShipmentStatus.IN_TRANSIT);

    private final ShipmentService shipments;
    private final ShipmentStatusHistoryRepository history;
    private final LocationObservationRepository locations;
    private final DispatchService dispatch;
    private final AuditService audit;

    public TrackingService(ShipmentService shipments, ShipmentStatusHistoryRepository history,
                           LocationObservationRepository locations, DispatchService dispatch, AuditService audit) {
        this.shipments = shipments; this.history = history; this.locations = locations;
        this.dispatch = dispatch; this.audit = audit;
    }

    /**
     * UC-08. A driver may only update shipments assigned to them. Repeating the current status is a
     * safe no-op (idempotent); every other transition goes through the lifecycle state machine.
     */
    @Transactional
    public TrackingResponse updateStatus(CurrentUser me, UUID shipmentId, StatusUpdateRequest r) {
        if (!DRIVER_STATUSES.contains(r.status())) {
            throw new Errors.BusinessRule("Only PICKED_UP, IN_TRANSIT, DELIVERED or DELIVERY_FAILED can be reported");
        }
        if ((r.latitude() == null) != (r.longitude() == null)) {
            throw new Errors.BusinessRule("latitude and longitude must be provided together");
        }
        Shipment s = shipments.requireForUpdate(me.tenantId(), shipmentId);
        Assignment a = authorizeActor(me, s);
        if (s.getStatus() != r.status()) {
            shipments.applyTransition(s, r.status(), me.userId(), r.note());
            audit.record(me.tenantId(), me.userId(), "SHIPMENT_STATUS_" + r.status(), "Shipment", s.getId(), s.getReference());
        }
        if (r.latitude() != null) {
            locations.save(new LocationObservation(me.tenantId(), s.getId(), a == null ? null : a.getVehicleId(),
                    r.latitude(), r.longitude(), null, source(me), Instant.now()));
        }
        return build(me, s);
    }

    /** Records a position for an active (picked-up / in-transit) shipment. */
    @Transactional
    public TrackingResponse recordLocation(CurrentUser me, UUID shipmentId, LocationRequest r) {
        Shipment s = shipments.require(me.tenantId(), shipmentId);
        Assignment a = authorizeActor(me, s);
        if (!TRACKABLE.contains(s.getStatus())) {
            throw new Errors.BusinessRule("Locations can only be recorded while the shipment is picked up or in transit");
        }
        locations.save(new LocationObservation(me.tenantId(), s.getId(), a == null ? null : a.getVehicleId(),
                r.latitude(), r.longitude(), r.accuracyM(), source(me), r.observedAt() != null ? r.observedAt() : Instant.now()));
        return build(me, s);
    }

    /** UC-09. */
    @Transactional(readOnly = true)
    public TrackingResponse track(CurrentUser me, UUID shipmentId) {
        return build(me, shipments.getVisible(me, shipmentId));
    }

    /** Drivers must be the assignee; staff with the status permission may act on behalf of drivers. */
    private Assignment authorizeActor(CurrentUser me, Shipment s) {
        Assignment latest = dispatch.findLatestForShipment(me.tenantId(), s.getId()).orElse(null);
        if (me.role() == Role.DRIVER) {
            Driver d = dispatch.myDriver(me);
            if (latest == null || !latest.getDriverId().equals(d.getId())) {
                throw new Errors.NotFound("Shipment not found");
            }
        }
        return latest;
    }

    private static String source(CurrentUser me) { return me.role() == Role.DRIVER ? "DRIVER" : "STAFF"; }

    private TrackingResponse build(CurrentUser me, Shipment s) {
        boolean customer = me.role() == Role.CUSTOMER_USER;
        List<HistoryEntry> entries = history.findByTenantIdAndShipmentIdOrderByChangedAtAsc(me.tenantId(), s.getId()).stream()
                .map(h -> new HistoryEntry(h.getFromStatus(), h.getToStatus(), h.getChangedAt(), customer ? null : h.getNote()))
                .toList();
        LocationView last = locations.findFirstByTenantIdAndShipmentIdOrderByObservedAtDesc(me.tenantId(), s.getId())
                .map(o -> new LocationView(o.getLatitude(), o.getLongitude(), o.getObservedAt())).orElse(null);
        return new TrackingResponse(s.getReference(), s.getStatus(), entries, last, s.getUpdatedAt());
    }
}
