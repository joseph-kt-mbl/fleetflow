package com.fleetflow.fleet;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface VehicleRepository extends JpaRepository<Vehicle, UUID> {
    Optional<Vehicle> findByIdAndTenantId(UUID id, UUID tenantId);
    boolean existsByTenantIdAndRegistrationNumber(UUID tenantId, String registrationNumber);
    Page<Vehicle> findByTenantId(UUID tenantId, Pageable pageable);
    Page<Vehicle> findByTenantIdAndStatus(UUID tenantId, VehicleStatus status, Pageable pageable);
    List<Vehicle> findByTenantId(UUID tenantId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from Vehicle v where v.id = :id and v.tenantId = :tenantId")
    Optional<Vehicle> findForUpdate(@Param("id") UUID id, @Param("tenantId") UUID tenantId);

    @Query("select v.status, count(v) from Vehicle v where v.tenantId = :tenantId group by v.status")
    List<Object[]> countByStatus(@Param("tenantId") UUID tenantId);
}
