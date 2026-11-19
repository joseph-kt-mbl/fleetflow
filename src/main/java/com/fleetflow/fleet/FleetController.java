package com.fleetflow.fleet;

import com.fleetflow.common.PageResponse;
import com.fleetflow.fleet.FleetDtos.DriverRequest;
import com.fleetflow.fleet.FleetDtos.DriverResponse;
import com.fleetflow.fleet.FleetDtos.DriverUpdate;
import com.fleetflow.fleet.FleetDtos.VehicleRequest;
import com.fleetflow.fleet.FleetDtos.VehicleResponse;
import com.fleetflow.fleet.FleetDtos.VehicleUpdate;
import com.fleetflow.security.CurrentUser;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class FleetController {
    private final FleetService fleet;

    public FleetController(FleetService fleet) { this.fleet = fleet; }

    @PostMapping("/vehicles")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('vehicle:create')")
    public VehicleResponse createVehicle(@Valid @RequestBody VehicleRequest r) { return fleet.createVehicle(CurrentUser.require(), r); }

    @GetMapping("/vehicles")
    @PreAuthorize("hasAuthority('vehicle:read')")
    public PageResponse<VehicleResponse> vehicles(@RequestParam(required = false) VehicleStatus status,
                                                  @RequestParam(defaultValue = "0") int page,
                                                  @RequestParam(defaultValue = "20") int size) {
        return fleet.listVehicles(CurrentUser.require(), status, page, size);
    }

    @GetMapping("/vehicles/{id}")
    @PreAuthorize("hasAuthority('vehicle:read')")
    public VehicleResponse vehicle(@PathVariable UUID id) { return fleet.getVehicle(CurrentUser.require(), id); }

    @PatchMapping("/vehicles/{id}")
    @PreAuthorize("hasAuthority('vehicle:update')")
    public VehicleResponse updateVehicle(@PathVariable UUID id, @Valid @RequestBody VehicleUpdate r) {
        return fleet.updateVehicle(CurrentUser.require(), id, r);
    }

    @PostMapping("/drivers")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('driver:create')")
    public DriverResponse createDriver(@Valid @RequestBody DriverRequest r) { return fleet.createDriver(CurrentUser.require(), r); }

    @GetMapping("/drivers")
    @PreAuthorize("hasAuthority('driver:read')")
    public PageResponse<DriverResponse> drivers(@RequestParam(required = false) DriverStatus status,
                                                @RequestParam(defaultValue = "0") int page,
                                                @RequestParam(defaultValue = "20") int size) {
        return fleet.listDrivers(CurrentUser.require(), status, page, size);
    }

    @GetMapping("/drivers/{id}")
    @PreAuthorize("hasAuthority('driver:read')")
    public DriverResponse driver(@PathVariable UUID id) { return fleet.getDriver(CurrentUser.require(), id); }

    @PatchMapping("/drivers/{id}")
    @PreAuthorize("hasAuthority('driver:update')")
    public DriverResponse updateDriver(@PathVariable UUID id, @Valid @RequestBody DriverUpdate r) {
        return fleet.updateDriver(CurrentUser.require(), id, r);
    }
}
