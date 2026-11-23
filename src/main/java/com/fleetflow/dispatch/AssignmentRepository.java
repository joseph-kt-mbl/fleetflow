package com.fleetflow.dispatch;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AssignmentRepository extends JpaRepository<Assignment, UUID> {
    Optional<Assignment> findByIdAndTenantId(UUID id, UUID tenantId);
    Page<Assignment> findByTenantId(UUID tenantId, Pageable pageable);
    Page<Assignment> findByTenantIdAndStatus(UUID tenantId, AssignmentStatus status, Pageable pageable);
    Page<Assignment> findByTenantIdAndDriverId(UUID tenantId, UUID driverId, Pageable pageable);
    Page<Assignment> findByTenantIdAndDriverIdAndStatus(UUID tenantId, UUID driverId, AssignmentStatus status, Pageable pageable);
    Page<Assignment> findByTenantIdAndVehicleId(UUID tenantId, UUID vehicleId, Pageable pageable);
    Page<Assignment> findByTenantIdAndVehicleIdAndStatus(UUID tenantId, UUID vehicleId, AssignmentStatus status, Pageable pageable);
    List<Assignment> findByTenantIdAndShipmentIdOrderByAssignedAtAsc(UUID tenantId, UUID shipmentId);
    Optional<Assignment> findFirstByTenantIdAndShipmentIdAndStatusIn(UUID tenantId, UUID shipmentId, Collection<AssignmentStatus> statuses);
    Optional<Assignment> findFirstByTenantIdAndShipmentIdOrderByAssignedAtDesc(UUID tenantId, UUID shipmentId);
    List<Assignment> findByTenantIdAndDriverIdAndStatusInOrderByPlannedStart(UUID tenantId, UUID driverId, Collection<AssignmentStatus> statuses);

    @Query("select count(a) from Assignment a where a.tenantId = :tenantId and a.driverId = :driverId "
            + "and a.status in :statuses and a.plannedStart < :end and a.plannedEnd > :start")
    long countDriverOverlap(@Param("tenantId") UUID tenantId, @Param("driverId") UUID driverId,
                            @Param("statuses") Collection<AssignmentStatus> statuses,
                            @Param("start") Instant start, @Param("end") Instant end);

    @Query("select count(a) from Assignment a where a.tenantId = :tenantId and a.vehicleId = :vehicleId "
            + "and a.status in :statuses and a.plannedStart < :end and a.plannedEnd > :start")
    long countVehicleOverlap(@Param("tenantId") UUID tenantId, @Param("vehicleId") UUID vehicleId,
                             @Param("statuses") Collection<AssignmentStatus> statuses,
                             @Param("start") Instant start, @Param("end") Instant end);

    @Query("select count(a) from Assignment a where a.tenantId = :tenantId and a.vehicleId = :vehicleId and a.status in :statuses")
    long countActiveForVehicle(@Param("tenantId") UUID tenantId, @Param("vehicleId") UUID vehicleId,
                               @Param("statuses") Collection<AssignmentStatus> statuses);

    @Query("select count(a) from Assignment a where a.tenantId = :tenantId and a.status in :statuses")
    long countActive(@Param("tenantId") UUID tenantId, @Param("statuses") Collection<AssignmentStatus> statuses);
}
