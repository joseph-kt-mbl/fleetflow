package com.fleetflow.dispatch;

import com.fleetflow.fleet.FleetDtos.DriverResponse;
import com.fleetflow.fleet.FleetDtos.VehicleResponse;
import com.fleetflow.shipment.ShipmentDtos.ShipmentResponse;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class DispatchDtos {
    private DispatchDtos() {}

    public record AssignRequest(@NotNull UUID shipmentId, @NotNull UUID driverId, @NotNull UUID vehicleId,
                                @NotNull Instant plannedStart, @NotNull Instant plannedEnd) {}

    public record ReassignRequest(@NotNull UUID driverId, @NotNull UUID vehicleId, @NotNull Instant plannedStart,
                                  @NotNull Instant plannedEnd, @NotBlank @Size(max = 400) String reason) {}

    public record CancelAssignmentRequest(@NotBlank @Size(max = 500) String reason) {}

    public record AssignmentResponse(UUID id, UUID shipmentId, UUID driverId, UUID vehicleId, Instant plannedStart,
                                     Instant plannedEnd, AssignmentStatus status, UUID assignedBy, Instant assignedAt,
                                     String cancelReason) {
        public static AssignmentResponse from(Assignment a) {
            return new AssignmentResponse(a.getId(), a.getShipmentId(), a.getDriverId(), a.getVehicleId(),
                    a.getPlannedStart(), a.getPlannedEnd(), a.getStatus(), a.getAssignedBy(), a.getAssignedAt(), a.getCancelReason());
        }
    }

    /** Driver view: the assignment together with the shipment to perform. */
    public record MyAssignment(AssignmentResponse assignment, ShipmentResponse shipment) {}

    /** A driver that the window excludes, with the machine-readable reason so the UI can explain it. */
    public record IneligibleDriver(UUID id, String firstName, String lastName, String licenseNumber, String reason) {}

    public record EligibleResources(List<DriverResponse> drivers, List<VehicleResponse> vehicles,
                                    List<IneligibleDriver> ineligibleDrivers) {}
}
