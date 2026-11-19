package com.fleetflow.shipment;

import com.fleetflow.common.PageResponse;
import com.fleetflow.security.CurrentUser;
import com.fleetflow.shipment.ShipmentDtos.ReasonRequest;
import com.fleetflow.shipment.ShipmentDtos.ShipmentRequest;
import com.fleetflow.shipment.ShipmentDtos.ShipmentResponse;
import com.fleetflow.shipment.ShipmentDtos.ShipmentUpdate;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/shipments")
public class ShipmentController {
    private final ShipmentService service;

    public ShipmentController(ShipmentService service) { this.service = service; }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('shipment:create')")
    public ShipmentResponse create(@Valid @RequestBody ShipmentRequest r) { return service.create(CurrentUser.require(), r); }

    @GetMapping
    @PreAuthorize("hasAuthority('shipment:read')")
    public PageResponse<ShipmentResponse> list(@RequestParam(required = false) ShipmentStatus status,
                                               @RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "20") int size) {
        return service.list(CurrentUser.require(), status, page, size);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAuthority('shipment:read')")
    public ShipmentResponse get(@PathVariable UUID id) { return service.get(CurrentUser.require(), id); }

    @PatchMapping("/{id}")
    @PreAuthorize("hasAuthority('shipment:update')")
    public ShipmentResponse update(@PathVariable UUID id, @Valid @RequestBody ShipmentUpdate r) {
        return service.update(CurrentUser.require(), id, r);
    }

    @PostMapping("/{id}/submit")
    @PreAuthorize("hasAuthority('shipment:update')")
    public ShipmentResponse submit(@PathVariable UUID id) { return service.submit(CurrentUser.require(), id); }

    @PostMapping("/{id}/hold")
    @PreAuthorize("hasAuthority('shipment:update')")
    public ShipmentResponse hold(@PathVariable UUID id, @Valid @RequestBody ReasonRequest r) {
        return service.hold(CurrentUser.require(), id, r.reason());
    }

    @PostMapping("/{id}/release")
    @PreAuthorize("hasAuthority('shipment:update')")
    public ShipmentResponse release(@PathVariable UUID id) { return service.release(CurrentUser.require(), id); }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAuthority('shipment:cancel')")
    public ShipmentResponse cancel(@PathVariable UUID id, @Valid @RequestBody ReasonRequest r) {
        return service.cancel(CurrentUser.require(), id, r.reason());
    }
}
