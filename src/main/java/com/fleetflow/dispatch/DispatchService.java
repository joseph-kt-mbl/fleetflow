package com.fleetflow.dispatch;

import com.fleetflow.common.audit.AuditService;
import com.fleetflow.common.Errors;
import com.fleetflow.common.PageResponse;
import com.fleetflow.dispatch.DispatchDtos.AssignRequest;
import com.fleetflow.dispatch.DispatchDtos.AssignmentResponse;
import com.fleetflow.dispatch.DispatchDtos.EligibleResources;
import com.fleetflow.dispatch.DispatchDtos.IneligibleDriver;
import com.fleetflow.dispatch.DispatchDtos.MyAssignment;
import com.fleetflow.dispatch.DispatchDtos.ReassignRequest;
import com.fleetflow.fleet.Driver;
import com.fleetflow.fleet.DriverStatus;
import com.fleetflow.fleet.FleetDtos.DriverResponse;
import com.fleetflow.fleet.FleetDtos.VehicleResponse;
import com.fleetflow.fleet.FleetService;
import com.fleetflow.fleet.Vehicle;
import com.fleetflow.fleet.VehicleStatus;
import com.fleetflow.security.CurrentUser;
import com.fleetflow.shipment.Shipment;
import com.fleetflow.shipment.ShipmentDtos.ShipmentResponse;
import com.fleetflow.shipment.ShipmentService;
import com.fleetflow.shipment.ShipmentStatus;
import com.fleetflow.shipment.ShipmentStatusChanged;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DispatchService {
    private final AssignmentRepository assignments;
    private final ShipmentService shipments;
    private final FleetService fleet;
    private final AuditService audit;
    private final ApplicationEventPublisher events;

    public DispatchService(AssignmentRepository assignments, ShipmentService shipments, FleetService fleet,
                           AuditService audit, ApplicationEventPublisher events) {
        this.assignments = assignments; this.shipments = shipments; this.fleet = fleet;
        this.audit = audit; this.events = events;
    }

    // ---------------- UC-07 assign ----------------
    /**
     * Lock order is always shipment -> driver -> vehicle, so concurrent dispatchers are serialised and
     * cannot double-book a resource. A repeated identical request returns the existing assignment.
     */
    @Transactional
    public AssignmentResponse assign(CurrentUser me, AssignRequest r) {
        Shipment s = shipments.requireForUpdate(me.tenantId(), r.shipmentId());
        Optional<Assignment> existing = assignments.findFirstByTenantIdAndShipmentIdAndStatusIn(
                me.tenantId(), s.getId(), Assignment.ACTIVE);
        if (existing.isPresent()) {
            Assignment e = existing.get();
            if (e.getDriverId().equals(r.driverId()) && e.getVehicleId().equals(r.vehicleId())
                    && e.getPlannedStart().equals(r.plannedStart()) && e.getPlannedEnd().equals(r.plannedEnd())) {
                return AssignmentResponse.from(e); // idempotent retry
            }
            throw new Errors.Conflict("Shipment already has an active assignment");
        }
        if (s.getStatus() != ShipmentStatus.PENDING_DISPATCH) {
            throw new Errors.BusinessRule("Shipment is not awaiting dispatch (status " + s.getStatus() + ")");
        }
        Assignment a = createAssignment(me, s, r.driverId(), r.vehicleId(), r.plannedStart(), r.plannedEnd());
        shipments.applyTransition(s, ShipmentStatus.ASSIGNED, me.userId(), "Assigned to driver and vehicle");
        publishCreated(a, s);
        return AssignmentResponse.from(a);
    }

    /** FR-DSP-06: change an assignment (cancel + new assignment, with audit trail). */
    @Transactional
    public AssignmentResponse reassign(CurrentUser me, UUID id, ReassignRequest r) {
        Assignment old = require(me.tenantId(), id);
        Shipment s = shipments.requireForUpdate(me.tenantId(), old.getShipmentId());
        if (!old.isCancellable() || s.getStatus() != ShipmentStatus.ASSIGNED) {
            throw new Errors.BusinessRule("Only planned or accepted assignments can be changed");
        }
        old.cancel("Reassigned: " + r.reason());
        Assignment a = createAssignment(me, s, r.driverId(), r.vehicleId(), r.plannedStart(), r.plannedEnd());
        refreshVehicleUsage(me.tenantId(), old.getVehicleId());
        driverUserId(me.tenantId(), old.getDriverId()).ifPresent(u -> events.publishEvent(
                new AssignmentCancelled(me.tenantId(), old.getId(), s.getId(), s.getReference(), u, "Reassigned: " + r.reason())));
        audit.record(me.tenantId(), me.userId(), "ASSIGNMENT_REASSIGNED", "Assignment", a.getId(), "replaces " + old.getId());
        publishCreated(a, s);
        return AssignmentResponse.from(a);
    }

    @Transactional
    public AssignmentResponse cancel(CurrentUser me, UUID id, String reason) {
        Assignment a = require(me.tenantId(), id);
        Shipment s = shipments.requireForUpdate(me.tenantId(), a.getShipmentId());
        if (!a.isCancellable()) throw new Errors.BusinessRule("Only planned or accepted assignments can be cancelled");
        a.cancel(reason);
        if (s.getStatus() == ShipmentStatus.ASSIGNED) {
            shipments.applyTransition(s, ShipmentStatus.PENDING_DISPATCH, me.userId(), "Assignment cancelled: " + reason);
        }
        refreshVehicleUsage(me.tenantId(), a.getVehicleId());
        audit.record(me.tenantId(), me.userId(), "ASSIGNMENT_CANCELLED", "Assignment", a.getId(), reason);
        driverUserId(me.tenantId(), a.getDriverId()).ifPresent(u -> events.publishEvent(
                new AssignmentCancelled(me.tenantId(), a.getId(), s.getId(), s.getReference(), u, reason)));
        return AssignmentResponse.from(a);
    }

    private Assignment createAssignment(CurrentUser me, Shipment s, UUID driverId, UUID vehicleId, Instant start, Instant end) {
        if (!start.isBefore(end)) throw new Errors.BusinessRule("plannedStart must be before plannedEnd");
        Driver d = fleet.lockDriver(me.tenantId(), driverId);
        Vehicle v = fleet.lockVehicle(me.tenantId(), vehicleId);

        if (d.getStatus() != DriverStatus.ACTIVE) throw new Errors.BusinessRule("Driver is not active");
        if (licenseExpired(d, end)) throw new Errors.BusinessRule("Driver's licence expires before the planned end");
        if (assignments.countDriverOverlap(me.tenantId(), d.getId(), Assignment.ACTIVE, start, end) > 0) {
            throw new Errors.Conflict("Driver has a conflicting assignment in that period");
        }
        if (v.getStatus() == VehicleStatus.MAINTENANCE || v.getStatus() == VehicleStatus.INACTIVE) {
            throw new Errors.BusinessRule("Vehicle is not available (" + v.getStatus() + ")");
        }
        if (exceedsCapacity(v, s)) throw new Errors.BusinessRule("Shipment exceeds the vehicle's capacity");
        if (assignments.countVehicleOverlap(me.tenantId(), v.getId(), Assignment.ACTIVE, start, end) > 0) {
            throw new Errors.Conflict("Vehicle has a conflicting assignment in that period");
        }

        Assignment a = assignments.save(new Assignment(me.tenantId(), s.getId(), d.getId(), v.getId(), start, end, me.userId()));
        refreshVehicleUsage(me.tenantId(), v.getId());
        audit.record(me.tenantId(), me.userId(), "ASSIGNMENT_CREATED", "Assignment", a.getId(),
                s.getReference() + " driver=" + d.getId() + " vehicle=" + v.getId());
        return a;
    }

    private void publishCreated(Assignment a, Shipment s) {
        events.publishEvent(new AssignmentCreated(a.getTenantId(), a.getId(), s.getId(), s.getReference(),
                driverUserId(a.getTenantId(), a.getDriverId()).orElse(null), s.getCustomerId(), a.getAssignedBy()));
    }

    private Optional<UUID> driverUserId(UUID tenantId, UUID driverId) {
        return Optional.ofNullable(fleet.requireDriver(tenantId, driverId).getUserId());
    }

    private static boolean licenseExpired(Driver d, Instant plannedEnd) {
        return d.getLicenseExpiry() != null && d.getLicenseExpiry().isBefore(LocalDate.ofInstant(plannedEnd, ZoneOffset.UTC));
    }

    private static boolean exceedsCapacity(Vehicle v, Shipment s) {
        boolean weight = v.getCapacityKg() != null && s.getWeightKg() != null && s.getWeightKg().compareTo(v.getCapacityKg()) > 0;
        boolean volume = v.getCapacityVolume() != null && s.getVolume() != null && s.getVolume().compareTo(v.getCapacityVolume()) > 0;
        return weight || volume;
    }

    private void refreshVehicleUsage(UUID tenantId, UUID vehicleId) {
        fleet.syncVehicleUsage(tenantId, vehicleId, assignments.countActiveForVehicle(tenantId, vehicleId, Assignment.ACTIVE) > 0);
    }

    // ---------------- reads ----------------
    @Transactional(readOnly = true)
    public PageResponse<AssignmentResponse> list(CurrentUser me, AssignmentStatus status, int page, int size) {
        Pageable p = PageResponse.pageable(page, size, Sort.by(Sort.Direction.DESC, "assignedAt"));
        return PageResponse.of(status == null ? assignments.findByTenantId(me.tenantId(), p)
                : assignments.findByTenantIdAndStatus(me.tenantId(), status, p), AssignmentResponse::from);
    }

    @Transactional(readOnly = true)
    public AssignmentResponse get(CurrentUser me, UUID id) { return AssignmentResponse.from(require(me.tenantId(), id)); }

    /** Drivers see their own current and upcoming assignments (FR-DSP-07). */
    @Transactional(readOnly = true)
    public List<MyAssignment> mine(CurrentUser me) {
        Driver d = myDriver(me);
        return assignments.findByTenantIdAndDriverIdAndStatusInOrderByPlannedStart(me.tenantId(), d.getId(), Assignment.ACTIVE).stream()
                .map(a -> new MyAssignment(AssignmentResponse.from(a),
                        ShipmentResponse.from(shipments.require(me.tenantId(), a.getShipmentId()))))
                .toList();
    }

    @Transactional
    public AssignmentResponse accept(CurrentUser me, UUID id) {
        Driver d = myDriver(me);
        Assignment a = require(me.tenantId(), id);
        if (!a.getDriverId().equals(d.getId())) throw new Errors.NotFound("Assignment not found");
        if (a.getStatus() == AssignmentStatus.ACCEPTED) return AssignmentResponse.from(a); // idempotent
        if (a.getStatus() != AssignmentStatus.PLANNED) throw new Errors.BusinessRule("Assignment can no longer be accepted");
        a.setStatus(AssignmentStatus.ACCEPTED);
        audit.record(me.tenantId(), me.userId(), "ASSIGNMENT_ACCEPTED", "Assignment", a.getId(), null);
        return AssignmentResponse.from(a);
    }

    /** Drivers and vehicles that could take the shipment in the given window. */
    @Transactional(readOnly = true)
    public EligibleResources eligible(CurrentUser me, UUID shipmentId, Instant start, Instant end) {
        if (start == null || end == null || !start.isBefore(end)) throw new Errors.BusinessRule("A valid start/end window is required");
        Shipment s = shipments.require(me.tenantId(), shipmentId);
        List<DriverResponse> drivers = new ArrayList<>();
        List<IneligibleDriver> ineligible = new ArrayList<>();
        for (Driver d : fleet.allDrivers(me.tenantId())) {
            String reason = ineligibleReason(me.tenantId(), d, start, end);
            if (reason == null) drivers.add(DriverResponse.from(d));
            else ineligible.add(new IneligibleDriver(d.getId(), d.getFirstName(), d.getLastName(),
                    d.getLicenseNumber(), reason));
        }
        List<VehicleResponse> vehicles = fleet.allVehicles(me.tenantId()).stream()
                .filter(v -> v.getStatus() == VehicleStatus.AVAILABLE || v.getStatus() == VehicleStatus.ASSIGNED)
                .filter(v -> !exceedsCapacity(v, s))
                .filter(v -> assignments.countVehicleOverlap(me.tenantId(), v.getId(), Assignment.ACTIVE, start, end) == 0)
                .map(VehicleResponse::from).toList();
        return new EligibleResources(drivers, vehicles, ineligible);
    }

    /** Null when the driver can take the window, otherwise INACTIVE, LICENSE_EXPIRED or OVERLAP. */
    private String ineligibleReason(UUID tenantId, Driver d, Instant start, Instant end) {
        if (d.getStatus() != DriverStatus.ACTIVE) return "INACTIVE";
        if (licenseExpired(d, end)) return "LICENSE_EXPIRED";
        if (assignments.countDriverOverlap(tenantId, d.getId(), Assignment.ACTIVE, start, end) > 0) return "OVERLAP";
        return null;
    }

    // ---------------- internal API ----------------
    @Transactional(readOnly = true)
    public Optional<Assignment> findLatestForShipment(UUID tenantId, UUID shipmentId) {
        return assignments.findFirstByTenantIdAndShipmentIdOrderByAssignedAtDesc(tenantId, shipmentId);
    }

    @Transactional(readOnly = true)
    public Driver myDriver(CurrentUser me) {
        return fleet.findDriverByUser(me.tenantId(), me.userId())
                .orElseThrow(() -> new AccessDeniedException("The current user is not linked to a driver record"));
    }

    private Assignment require(UUID tenantId, UUID id) {
        return assignments.findByIdAndTenantId(id, tenantId).orElseThrow(() -> new Errors.NotFound("Assignment not found"));
    }

    /** Keeps the assignment in step with the shipment lifecycle (runs inside the publisher's transaction). */
    @EventListener
    public void onShipmentStatusChanged(ShipmentStatusChanged e) {
        Optional<Assignment> active = assignments.findFirstByTenantIdAndShipmentIdAndStatusIn(
                e.tenantId(), e.shipmentId(), Assignment.ACTIVE);
        if (active.isEmpty()) return;
        Assignment a = active.get();
        switch (e.to()) {
            case PICKED_UP -> a.setStatus(AssignmentStatus.IN_PROGRESS);
            case DELIVERED -> { a.setStatus(AssignmentStatus.COMPLETED); refreshVehicleUsage(e.tenantId(), a.getVehicleId()); }
            case DELIVERY_FAILED -> { a.setStatus(AssignmentStatus.FAILED); refreshVehicleUsage(e.tenantId(), a.getVehicleId()); }
            case CANCELLED -> { a.cancel("Shipment cancelled"); refreshVehicleUsage(e.tenantId(), a.getVehicleId()); }
            default -> { }
        }
    }
}
