package com.fleetflow.shipment;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public final class ShipmentDtos {
    private ShipmentDtos() {}

    public record PlaceDto(@NotBlank @Size(max = 255) String address, @NotBlank @Size(max = 100) String city,
                           @NotBlank @Size(max = 100) String country) {}

    /**
     * For pickup and for destination send EITHER the place itself (pickup / destination) OR the id of one of the
     * customer's saved addresses (pickupAddressId / destinationAddressId). A saved address is copied into the
     * shipment as a snapshot. submit=false keeps the shipment as DRAFT; default is to submit it for dispatch.
     */
    public record ShipmentRequest(
            @NotNull UUID customerId,
            @Valid PlaceDto pickup,
            UUID pickupAddressId,
            @Valid PlaceDto destination,
            UUID destinationAddressId,
            @NotBlank @Size(max = 1000) String cargoDescription,
            @Positive BigDecimal weightKg,
            @Positive BigDecimal volume,
            @NotNull Instant requestedPickupAt,
            @NotNull Instant requestedDeliveryBy,
            Boolean submit) {}

    /** Sending a place clears the link to a saved address; sending a saved address id re-copies it. */
    public record ShipmentUpdate(
            @Valid PlaceDto pickup,
            UUID pickupAddressId,
            @Valid PlaceDto destination,
            UUID destinationAddressId,
            @Size(max = 1000) String cargoDescription,
            @Positive BigDecimal weightKg,
            @Positive BigDecimal volume,
            Instant requestedPickupAt,
            Instant requestedDeliveryBy) {}

    public record ReasonRequest(@NotBlank @Size(max = 500) String reason) {}

    public record ShipmentResponse(UUID id, String reference, UUID customerId, PlaceDto pickup, UUID pickupAddressId,
                                   PlaceDto destination, UUID destinationAddressId, String cargoDescription, BigDecimal weightKg, BigDecimal volume,
                                   Instant requestedPickupAt, Instant requestedDeliveryBy, ShipmentStatus status,
                                   Instant createdAt, Instant updatedAt, Instant deliveredAt) {
        public static ShipmentResponse from(Shipment s) {
            return new ShipmentResponse(s.getId(), s.getReference(), s.getCustomerId(),
                    new PlaceDto(s.getPickupAddress(), s.getPickupCity(), s.getPickupCountry()), s.getPickupAddressId(),
                    new PlaceDto(s.getDestinationAddress(), s.getDestinationCity(), s.getDestinationCountry()),
                    s.getDestinationAddressId(), s.getCargoDescription(), s.getWeightKg(), s.getVolume(), s.getRequestedPickupAt(),
                    s.getRequestedDeliveryBy(), s.getStatus(), s.getCreatedAt(), s.getUpdatedAt(), s.getDeliveredAt());
        }
    }
}
