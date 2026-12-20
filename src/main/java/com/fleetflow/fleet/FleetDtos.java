package com.fleetflow.fleet;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public final class FleetDtos {
    private FleetDtos() {}

    public record VehicleRequest(
            @NotBlank @Size(max = 32) String registrationNumber,
            @NotBlank @Size(max = 60) String make,
            @NotBlank @Size(max = 60) String model,
            @NotNull VehicleType type,
            @NotNull @Positive BigDecimal capacityKg,
            @Positive BigDecimal capacityVolume) {}

    /** Partial update: null fields are left unchanged. The registration number is immutable. */
    public record VehicleUpdate(
            @Size(max = 60) String make,
            @Size(max = 60) String model,
            VehicleType type,
            @Positive BigDecimal capacityKg,
            @Positive BigDecimal capacityVolume,
            VehicleStatus status) {}

    public record VehicleResponse(UUID id, String registrationNumber, String make, String model, VehicleType type,
                                  BigDecimal capacityKg, BigDecimal capacityVolume, VehicleStatus status, Instant createdAt) {
        public static VehicleResponse from(Vehicle v) {
            return new VehicleResponse(v.getId(), v.getRegistrationNumber(), v.getMake(), v.getModel(), v.getType(),
                    v.getCapacityKg(), v.getCapacityVolume(), v.getStatus(), v.getCreatedAt());
        }
    }

    public record DriverRequest(
            @NotBlank @Size(max = 60) String firstName,
            @NotBlank @Size(max = 60) String lastName,
            @Size(max = 40) String phone,
            @Email @Size(max = 254) String email,
            @NotBlank @Size(max = 40) String licenseNumber,
            @NotNull LocalDate licenseExpiry,
            UUID userId) {}

    public record DriverUpdate(
            @Size(max = 60) String firstName,
            @Size(max = 60) String lastName,
            @Size(max = 40) String phone,
            @Email @Size(max = 254) String email,
            @Size(max = 40) String licenseNumber,
            LocalDate licenseExpiry,
            DriverStatus status,
            UUID userId) {}

    public record DriverResponse(UUID id, UUID userId, String firstName, String lastName, String phone, String email,
                                 String licenseNumber, LocalDate licenseExpiry, DriverStatus status, Instant createdAt,
                                 boolean provisionalLicense) {
        public static DriverResponse from(Driver d) {
            return new DriverResponse(d.getId(), d.getUserId(), d.getFirstName(), d.getLastName(), d.getPhone(),
                    d.getEmail(), d.getLicenseNumber(), d.getLicenseExpiry(), d.getStatus(), d.getCreatedAt(),
                    d.hasProvisionalLicense());
        }
    }
}
