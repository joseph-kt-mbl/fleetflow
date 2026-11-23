package com.fleetflow.dispatch;

import com.fleetflow.common.PageResponse;
import com.fleetflow.dispatch.AssignmentHistoryService.HistoryItem;
import com.fleetflow.security.CurrentUser;
import java.util.List;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class AssignmentHistoryController {
    private final AssignmentHistoryService history;

    public AssignmentHistoryController(AssignmentHistoryService history) { this.history = history; }

    @GetMapping("/drivers/{driverId}/assignments")
    @PreAuthorize("hasAuthority('dispatch:read')")
    public PageResponse<HistoryItem> driver(@PathVariable UUID driverId,
                                            @RequestParam(required = false) AssignmentStatus status,
                                            @RequestParam(defaultValue = "0") int page,
                                            @RequestParam(defaultValue = "20") int size) {
        return history.forDriver(CurrentUser.require(), driverId, status, page, size);
    }

    @GetMapping("/vehicles/{vehicleId}/assignments")
    @PreAuthorize("hasAuthority('dispatch:read')")
    public PageResponse<HistoryItem> vehicle(@PathVariable UUID vehicleId,
                                             @RequestParam(required = false) AssignmentStatus status,
                                             @RequestParam(defaultValue = "0") int page,
                                             @RequestParam(defaultValue = "20") int size) {
        return history.forVehicle(CurrentUser.require(), vehicleId, status, page, size);
    }

    @GetMapping("/shipments/{shipmentId}/assignments")
    @PreAuthorize("hasAuthority('dispatch:read')")
    public List<HistoryItem> shipment(@PathVariable UUID shipmentId) {
        return history.forShipment(CurrentUser.require(), shipmentId);
    }

    /** The signed-in driver's own history, including finished assignments (/assignments/my shows only active ones). */
    @GetMapping("/assignments/my/history")
    @PreAuthorize("hasAuthority('shipment:update_status')")
    public PageResponse<HistoryItem> mine(@RequestParam(required = false) AssignmentStatus status,
                                          @RequestParam(defaultValue = "0") int page,
                                          @RequestParam(defaultValue = "20") int size) {
        return history.forCurrentDriver(CurrentUser.require(), status, page, size);
    }
}
