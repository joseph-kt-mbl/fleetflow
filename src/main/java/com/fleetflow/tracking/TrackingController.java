package com.fleetflow.tracking;

import com.fleetflow.security.CurrentUser;
import com.fleetflow.tracking.TrackingDtos.LocationRequest;
import com.fleetflow.tracking.TrackingDtos.StatusUpdateRequest;
import com.fleetflow.tracking.TrackingDtos.TrackingResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/shipments/{shipmentId}")
public class TrackingController {
    private final TrackingService service;

    public TrackingController(TrackingService service) { this.service = service; }

    @PostMapping("/status-updates")
    @PreAuthorize("hasAuthority('shipment:update_status')")
    public TrackingResponse statusUpdate(@PathVariable UUID shipmentId, @Valid @RequestBody StatusUpdateRequest r) {
        return service.updateStatus(CurrentUser.require(), shipmentId, r);
    }

    @PostMapping("/locations")
    @PreAuthorize("hasAuthority('shipment:update_status')")
    public TrackingResponse location(@PathVariable UUID shipmentId, @Valid @RequestBody LocationRequest r) {
        return service.recordLocation(CurrentUser.require(), shipmentId, r);
    }

    @GetMapping("/tracking")
    @PreAuthorize("hasAuthority('shipment:read')")
    public TrackingResponse tracking(@PathVariable UUID shipmentId) { return service.track(CurrentUser.require(), shipmentId); }
}
