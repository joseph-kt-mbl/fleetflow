package com.fleetflow.shipment;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ShipmentRepository extends JpaRepository<Shipment, UUID> {
    Optional<Shipment> findByIdAndTenantId(UUID id, UUID tenantId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Shipment s where s.id = :id and s.tenantId = :tenantId")
    Optional<Shipment> findForUpdate(@Param("id") UUID id, @Param("tenantId") UUID tenantId);

    Page<Shipment> findByTenantId(UUID tenantId, Pageable pageable);
    Page<Shipment> findByTenantIdAndStatus(UUID tenantId, ShipmentStatus status, Pageable pageable);
    Page<Shipment> findByTenantIdAndCustomerIdIn(UUID tenantId, Collection<UUID> customerIds, Pageable pageable);
    Page<Shipment> findByTenantIdAndCustomerIdInAndStatus(UUID tenantId, Collection<UUID> customerIds, ShipmentStatus status, Pageable pageable);

    @Query("select s.status, count(s) from Shipment s where s.tenantId = :tenantId "
            + "and s.createdAt >= :from and s.createdAt < :to group by s.status")
    List<Object[]> countByStatus(@Param("tenantId") UUID tenantId, @Param("from") Instant from, @Param("to") Instant to);

    @Query("select s from Shipment s where s.tenantId = :tenantId and s.status = com.fleetflow.shipment.ShipmentStatus.DELIVERED "
            + "and s.deliveredAt >= :from and s.deliveredAt < :to")
    List<Shipment> findDelivered(@Param("tenantId") UUID tenantId, @Param("from") Instant from, @Param("to") Instant to);
}
