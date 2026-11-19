package com.fleetflow.tracking;

import com.fleetflow.shipment.ShipmentStatus;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public final class TrackingDtos {
    private TrackingDtos() {}

    /** Optional coordinates (both or none) are stored as a location observation. */
    public record StatusUpdateRequest(
            @NotNull ShipmentStatus status,
            @Size(max = 500) String note,
            @DecimalMin("-90") @DecimalMax("90") Double latitude,
            @DecimalMin("-180") @DecimalMax("180") Double longitude) {}

    public record LocationRequest(
            @NotNull @DecimalMin("-90") @DecimalMax("90") Double latitude,
            @NotNull @DecimalMin("-180") @DecimalMax("180") Double longitude,
            @PositiveOrZero Double accuracyM,
            Instant observedAt) {}

    public record HistoryEntry(ShipmentStatus from, ShipmentStatus to, Instant changedAt, String note) {}

    public record LocationView(double latitude, double longitude, Instant observedAt) {}

    public record TrackingResponse(String reference, ShipmentStatus status, List<HistoryEntry> history,
                                   LocationView lastLocation, Instant lastUpdatedAt) {}
}
