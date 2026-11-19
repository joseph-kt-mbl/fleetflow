package com.fleetflow.analytics;

import com.fleetflow.dispatch.Assignment;
import com.fleetflow.dispatch.AssignmentRepository;
import com.fleetflow.fleet.DriverRepository;
import com.fleetflow.fleet.VehicleRepository;
import com.fleetflow.security.CurrentUser;
import com.fleetflow.shipment.Shipment;
import com.fleetflow.shipment.ShipmentRepository;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Tenant-scoped operational indicators computed directly from the (single) application database. */
@Service
public class AnalyticsService {
    public record ShipmentCounts(LocalDate from, LocalDate to, long total, Map<String, Long> byStatus) {}
    public record FleetUtilization(Map<String, Long> vehiclesByStatus, Map<String, Long> driversByStatus,
                                   long activeAssignments, double vehicleUtilizationPercent) {}
    public record DeliveryPerformance(LocalDate from, LocalDate to, long delivered, long onTime,
                                      double onTimePercent, double averageLeadTimeHours) {}

    private final ShipmentRepository shipments;
    private final VehicleRepository vehicles;
    private final DriverRepository drivers;
    private final AssignmentRepository assignments;

    public AnalyticsService(ShipmentRepository shipments, VehicleRepository vehicles, DriverRepository drivers,
                            AssignmentRepository assignments) {
        this.shipments = shipments; this.vehicles = vehicles; this.drivers = drivers; this.assignments = assignments;
    }

    private static Instant start(LocalDate d) { return d.atStartOfDay().toInstant(ZoneOffset.UTC); }
    private static Instant endExclusive(LocalDate d) { return d.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC); }

    @Transactional(readOnly = true)
    public ShipmentCounts shipmentCounts(CurrentUser me, LocalDate from, LocalDate to) {
        LocalDate t = to != null ? to : LocalDate.now(ZoneOffset.UTC);
        LocalDate f = from != null ? from : t.minusDays(29);
        Map<String, Long> byStatus = toMap(shipments.countByStatus(me.tenantId(), start(f), endExclusive(t)));
        return new ShipmentCounts(f, t, byStatus.values().stream().mapToLong(Long::longValue).sum(), byStatus);
    }

    @Transactional(readOnly = true)
    public FleetUtilization fleetUtilization(CurrentUser me) {
        Map<String, Long> v = toMap(vehicles.countByStatus(me.tenantId()));
        Map<String, Long> d = toMap(drivers.countByStatus(me.tenantId()));
        long usable = v.values().stream().mapToLong(Long::longValue).sum() - v.getOrDefault("INACTIVE", 0L);
        double util = usable == 0 ? 0 : 100.0 * v.getOrDefault("ASSIGNED", 0L) / usable;
        return new FleetUtilization(v, d, assignments.countActive(me.tenantId(), Assignment.ACTIVE), round(util));
    }

    @Transactional(readOnly = true)
    public DeliveryPerformance deliveryPerformance(CurrentUser me, LocalDate from, LocalDate to) {
        LocalDate t = to != null ? to : LocalDate.now(ZoneOffset.UTC);
        LocalDate f = from != null ? from : t.minusDays(29);
        List<Shipment> delivered = shipments.findDelivered(me.tenantId(), start(f), endExclusive(t));
        long onTime = delivered.stream().filter(s -> !s.getDeliveredAt().isAfter(s.getRequestedDeliveryBy())).count();
        double avgHours = delivered.stream()
                .mapToDouble(s -> Duration.between(s.getCreatedAt(), s.getDeliveredAt()).toMinutes() / 60.0).average().orElse(0);
        double pct = delivered.isEmpty() ? 0 : 100.0 * onTime / delivered.size();
        return new DeliveryPerformance(f, t, delivered.size(), onTime, round(pct), round(avgHours));
    }

    private static Map<String, Long> toMap(List<Object[]> rows) {
        Map<String, Long> m = new TreeMap<>();
        for (Object[] r : rows) m.put(String.valueOf(r[0]), ((Number) r[1]).longValue());
        return m;
    }

    private static double round(double v) { return Math.round(v * 100.0) / 100.0; }
}
