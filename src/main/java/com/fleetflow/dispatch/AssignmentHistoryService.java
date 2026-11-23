package com.fleetflow.dispatch;

import com.fleetflow.common.PageResponse;
import com.fleetflow.fleet.Driver;
import com.fleetflow.fleet.FleetService;
import com.fleetflow.security.CurrentUser;
import com.fleetflow.shipment.ShipmentService;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Assignment history per driver, per vehicle and per shipment, including cancelled and failed ones (FR-FLT-08). */
@Service
public class AssignmentHistoryService {

    public record HistoryItem(UUID id, UUID shipmentId, String shipmentReference, UUID driverId, UUID vehicleId,
                              Instant plannedStart, Instant plannedEnd, AssignmentStatus status, UUID assignedBy,
                              Instant assignedAt, String cancelReason) {}

    private final AssignmentRepository assignments;
    private final FleetService fleet;
    private final ShipmentService shipments;

    public AssignmentHistoryService(AssignmentRepository assignments, FleetService fleet, ShipmentService shipments) {
        this.assignments = assignments; this.fleet = fleet; this.shipments = shipments;
    }

    /** Newest planned start first. */
    @Transactional(readOnly = true)
    public PageResponse<HistoryItem> forDriver(CurrentUser me, UUID driverId, AssignmentStatus status, int page, int size) {
        fleet.requireDriver(me.tenantId(), driverId); // 404 if it belongs to another company
        return driverPage(me, driverId, status, page, size);
    }

    /** A driver's own history (completed, failed and cancelled included). */
    @Transactional(readOnly = true)
    public PageResponse<HistoryItem> forCurrentDriver(CurrentUser me, AssignmentStatus status, int page, int size) {
        Driver driver = fleet.findDriverByUser(me.tenantId(), me.userId())
                .orElseThrow(() -> new AccessDeniedException("The current user is not linked to a driver record"));
        return driverPage(me, driver.getId(), status, page, size);
    }

    @Transactional(readOnly = true)
    public PageResponse<HistoryItem> forVehicle(CurrentUser me, UUID vehicleId, AssignmentStatus status, int page, int size) {
        fleet.requireVehicle(me.tenantId(), vehicleId);
        Pageable p = PageResponse.pageable(page, size, Sort.by(Sort.Direction.DESC, "plannedStart"));
        Page<Assignment> result = status == null
                ? assignments.findByTenantIdAndVehicleId(me.tenantId(), vehicleId, p)
                : assignments.findByTenantIdAndVehicleIdAndStatus(me.tenantId(), vehicleId, status, p);
        return toItems(me.tenantId(), result);
    }

    /** Oldest first, so it reads as the story of the shipment: first crew, cancellations, reassignments. */
    @Transactional(readOnly = true)
    public List<HistoryItem> forShipment(CurrentUser me, UUID shipmentId) {
        String reference = shipments.require(me.tenantId(), shipmentId).getReference();
        return assignments.findByTenantIdAndShipmentIdOrderByAssignedAtAsc(me.tenantId(), shipmentId).stream()
                .map(a -> item(a, reference)).toList();
    }

    private PageResponse<HistoryItem> driverPage(CurrentUser me, UUID driverId, AssignmentStatus status, int page, int size) {
        Pageable p = PageResponse.pageable(page, size, Sort.by(Sort.Direction.DESC, "plannedStart"));
        Page<Assignment> result = status == null
                ? assignments.findByTenantIdAndDriverId(me.tenantId(), driverId, p)
                : assignments.findByTenantIdAndDriverIdAndStatus(me.tenantId(), driverId, status, p);
        return toItems(me.tenantId(), result);
    }

    /** One shipment lookup per distinct shipment on the page, not per row. */
    private PageResponse<HistoryItem> toItems(UUID tenantId, Page<Assignment> result) {
        Map<UUID, String> references = new HashMap<>();
        return PageResponse.of(result, a -> item(a,
                references.computeIfAbsent(a.getShipmentId(), id -> shipments.require(tenantId, id).getReference())));
    }

    private static HistoryItem item(Assignment a, String reference) {
        return new HistoryItem(a.getId(), a.getShipmentId(), reference, a.getDriverId(), a.getVehicleId(),
                a.getPlannedStart(), a.getPlannedEnd(), a.getStatus(), a.getAssignedBy(), a.getAssignedAt(), a.getCancelReason());
    }
}
