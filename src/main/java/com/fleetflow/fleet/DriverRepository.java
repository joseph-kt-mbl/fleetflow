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

public interface DriverRepository extends JpaRepository<Driver, UUID> {
    Optional<Driver> findByIdAndTenantId(UUID id, UUID tenantId);
    Optional<Driver> findByTenantIdAndUserId(UUID tenantId, UUID userId);
    Optional<Driver> findFirstByTenantIdAndEmailIgnoreCaseAndUserIdIsNull(UUID tenantId, String email);
    boolean existsByTenantIdAndLicenseNumber(UUID tenantId, String licenseNumber);
    boolean existsByTenantIdAndUserId(UUID tenantId, UUID userId);
    Page<Driver> findByTenantId(UUID tenantId, Pageable pageable);
    Page<Driver> findByTenantIdAndStatus(UUID tenantId, DriverStatus status, Pageable pageable);
    List<Driver> findByTenantId(UUID tenantId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select d from Driver d where d.id = :id and d.tenantId = :tenantId")
    Optional<Driver> findForUpdate(@Param("id") UUID id, @Param("tenantId") UUID tenantId);

    @Query("select d.status, count(d) from Driver d where d.tenantId = :tenantId group by d.status")
    List<Object[]> countByStatus(@Param("tenantId") UUID tenantId);
}
