package com.fleetflow.analytics;

import com.fleetflow.analytics.AnalyticsService.DeliveryPerformance;
import com.fleetflow.analytics.AnalyticsService.FleetUtilization;
import com.fleetflow.analytics.AnalyticsService.ShipmentCounts;
import com.fleetflow.security.CurrentUser;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/analytics")
@PreAuthorize("hasAuthority('analytics:read')")
public class AnalyticsController {
    private final AnalyticsService service;

    public AnalyticsController(AnalyticsService service) { this.service = service; }

    @GetMapping("/shipments")
    public ShipmentCounts shipments(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                    @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.shipmentCounts(CurrentUser.require(), from, to);
    }

    @GetMapping("/fleet-utilization")
    public FleetUtilization fleetUtilization() { return service.fleetUtilization(CurrentUser.require()); }

    @GetMapping("/delivery-performance")
    public DeliveryPerformance deliveryPerformance(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.deliveryPerformance(CurrentUser.require(), from, to);
    }
}
