package com.fleetflow.fleet;

import com.fleetflow.common.audit.AuditService;
import com.fleetflow.common.Errors;
import com.fleetflow.common.PageResponse;
import com.fleetflow.fleet.FleetDtos.DriverRequest;
import com.fleetflow.fleet.FleetDtos.DriverResponse;
import com.fleetflow.fleet.FleetDtos.DriverUpdate;
import com.fleetflow.fleet.FleetDtos.VehicleRequest;
import com.fleetflow.fleet.FleetDtos.VehicleResponse;
import com.fleetflow.fleet.FleetDtos.VehicleUpdate;
import com.fleetflow.identity.MembershipService;
import com.fleetflow.security.CurrentUser;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FleetService {
    private final VehicleRepository vehicles;
    private final DriverRepository drivers;
    private final MembershipService memberships;
    private final AuditService audit;

    public FleetService(VehicleRepository vehicles, DriverRepository drivers, MembershipService memberships, AuditService audit) {
        this.vehicles = vehicles; this.drivers = drivers; this.memberships = memberships; this.audit = audit;
    }

    // ---------------- vehicles (UC-04) ----------------
    @Transactional
    public VehicleResponse createVehicle(CurrentUser me, VehicleRequest r) {
        String reg = r.registrationNumber().trim().toUpperCase(Locale.ROOT);
        if (vehicles.existsByTenantIdAndRegistrationNumber(me.tenantId(), reg)) {
            throw new Errors.Conflict("A vehicle with registration " + reg + " already exists");
        }
        Vehicle v = vehicles.save(new Vehicle(me.tenantId(), reg, r.make().trim(), r.model().trim(), r.type(),
                r.capacityKg(), r.capacityVolume()));
        audit.record(me.tenantId(), me.userId(), "VEHICLE_CREATED", "Vehicle", v.getId(), reg);
        return VehicleResponse.from(v);
    }

    @Transactional(readOnly = true)
    public PageResponse<VehicleResponse> listVehicles(CurrentUser me, VehicleStatus status, int page, int size) {
        Pageable p = PageResponse.pageable(page, size, Sort.by("registrationNumber"));
        return PageResponse.of(status == null ? vehicles.findByTenantId(me.tenantId(), p)
                : vehicles.findByTenantIdAndStatus(me.tenantId(), status, p), VehicleResponse::from);
    }

    @Transactional(readOnly = true)
    public VehicleResponse getVehicle(CurrentUser me, UUID id) { return VehicleResponse.from(requireVehicle(me.tenantId(), id)); }

    @Transactional
    public VehicleResponse updateVehicle(CurrentUser me, UUID id, VehicleUpdate r) {
        Vehicle v = vehicles.findForUpdate(id, me.tenantId()).orElseThrow(() -> new Errors.NotFound("Vehicle not found"));
        if (r.status() != null && r.status() != v.getStatus()) {
            if (r.status() == VehicleStatus.ASSIGNED) {
                throw new Errors.BusinessRule("ASSIGNED is managed by dispatch and cannot be set manually");
            }
            if (v.getStatus() == VehicleStatus.ASSIGNED) {
                throw new Errors.BusinessRule("Vehicle has active assignments; reassign or complete them first");
            }
            v.setStatus(r.status());
        }
        if (r.make() != null) v.setMake(r.make().trim());
        if (r.model() != null) v.setModel(r.model().trim());
        if (r.type() != null) v.setType(r.type());
        if (r.capacityKg() != null) v.setCapacityKg(r.capacityKg());
        if (r.capacityVolume() != null) v.setCapacityVolume(r.capacityVolume());
        audit.record(me.tenantId(), me.userId(), "VEHICLE_UPDATED", "Vehicle", v.getId(), "status=" + v.getStatus());
        return VehicleResponse.from(v);
    }

    // ---------------- drivers (UC-05) ----------------
    @Transactional
    public DriverResponse createDriver(CurrentUser me, DriverRequest r) {
        String license = r.licenseNumber().trim().toUpperCase(Locale.ROOT);
        if (drivers.existsByTenantIdAndLicenseNumber(me.tenantId(), license)) {
            throw new Errors.Conflict("A driver with licence " + license + " already exists");
        }
        checkUserLink(me.tenantId(), r.userId(), null);
        Driver d = drivers.save(new Driver(me.tenantId(), r.userId(), r.firstName().trim(), r.lastName().trim(),
                r.phone(), r.email(), license, r.licenseExpiry()));
        audit.record(me.tenantId(), me.userId(), "DRIVER_CREATED", "Driver", d.getId(), license);
        return DriverResponse.from(d);
    }

    @Transactional(readOnly = true)
    public PageResponse<DriverResponse> listDrivers(CurrentUser me, DriverStatus status, int page, int size) {
        Pageable p = PageResponse.pageable(page, size, Sort.by("lastName", "firstName"));
        return PageResponse.of(status == null ? drivers.findByTenantId(me.tenantId(), p)
                : drivers.findByTenantIdAndStatus(me.tenantId(), status, p), DriverResponse::from);
    }

    @Transactional(readOnly = true)
    public DriverResponse getDriver(CurrentUser me, UUID id) { return DriverResponse.from(requireDriver(me.tenantId(), id)); }

    @Transactional
    public DriverResponse updateDriver(CurrentUser me, UUID id, DriverUpdate r) {
        Driver d = drivers.findForUpdate(id, me.tenantId()).orElseThrow(() -> new Errors.NotFound("Driver not found"));
        if (r.userId() != null) {
            checkUserLink(me.tenantId(), r.userId(), d.getId());
            d.setUserId(r.userId());
        }
        if (r.firstName() != null) d.setFirstName(r.firstName().trim());
        if (r.lastName() != null) d.setLastName(r.lastName().trim());
        if (r.phone() != null) d.setPhone(r.phone());
        if (r.email() != null) d.setEmail(r.email());
        if (r.licenseNumber() != null) {
            String license = r.licenseNumber().trim().toUpperCase(Locale.ROOT);
            if (license.isEmpty()) throw new Errors.BusinessRule("licenseNumber cannot be blank");
            if (!license.equals(d.getLicenseNumber())) {
                if (drivers.existsByTenantIdAndLicenseNumber(me.tenantId(), license)) {
                    throw new Errors.Conflict("A driver with licence " + license + " already exists");
                }
                d.setLicenseNumber(license);
            }
        }
        if (r.licenseExpiry() != null) d.setLicenseExpiry(r.licenseExpiry());
        if (r.status() != null) d.setStatus(r.status());
        audit.record(me.tenantId(), me.userId(), "DRIVER_UPDATED", "Driver", d.getId(), "status=" + d.getStatus());
        return DriverResponse.from(d);
    }

    private void checkUserLink(UUID tenantId, UUID userId, UUID selfDriverId) {
        if (userId == null) return;
        if (!memberships.isActiveMember(tenantId, userId)) {
            throw new Errors.BusinessRule("The linked user is not an active member of this company");
        }
        drivers.findByTenantIdAndUserId(tenantId, userId).ifPresent(other -> {
            if (!other.getId().equals(selfDriverId)) throw new Errors.Conflict("That user is already linked to another driver");
        });
    }

    // ---------------- internal API used by dispatch / tracking / analytics ----------------
    @Transactional(readOnly = true)
    public Vehicle requireVehicle(UUID tenantId, UUID id) {
        return vehicles.findByIdAndTenantId(id, tenantId).orElseThrow(() -> new Errors.NotFound("Vehicle not found"));
    }

    @Transactional(readOnly = true)
    public Driver requireDriver(UUID tenantId, UUID id) {
        return drivers.findByIdAndTenantId(id, tenantId).orElseThrow(() -> new Errors.NotFound("Driver not found"));
    }

    /** Row locks serialise concurrent dispatch decisions on the same driver/vehicle. */
    @Transactional
    public Driver lockDriver(UUID tenantId, UUID id) {
        return drivers.findForUpdate(id, tenantId).orElseThrow(() -> new Errors.NotFound("Driver not found"));
    }

    @Transactional
    public Vehicle lockVehicle(UUID tenantId, UUID id) {
        return vehicles.findForUpdate(id, tenantId).orElseThrow(() -> new Errors.NotFound("Vehicle not found"));
    }

    @Transactional(readOnly = true)
    public Optional<Driver> findDriverByUser(UUID tenantId, UUID userId) { return drivers.findByTenantIdAndUserId(tenantId, userId); }

    @Transactional(readOnly = true)
    public List<Driver> allDrivers(UUID tenantId) { return drivers.findByTenantId(tenantId); }

    @Transactional(readOnly = true)
    public List<Vehicle> allVehicles(UUID tenantId) { return vehicles.findByTenantId(tenantId); }

    /** Keeps AVAILABLE/ASSIGNED in step with the existence of active assignments. */
    @Transactional
    public void syncVehicleUsage(UUID tenantId, UUID vehicleId, boolean inUse) {
        vehicles.findByIdAndTenantId(vehicleId, tenantId).ifPresent(v -> {
            if (inUse && v.getStatus() == VehicleStatus.AVAILABLE) v.setStatus(VehicleStatus.ASSIGNED);
            else if (!inUse && v.getStatus() == VehicleStatus.ASSIGNED) v.setStatus(VehicleStatus.AVAILABLE);
        });
    }
}
