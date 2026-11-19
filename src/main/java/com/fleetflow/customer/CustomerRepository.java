package com.fleetflow.customer;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerRepository extends JpaRepository<Customer, UUID> {
    Optional<Customer> findByIdAndTenantId(UUID id, UUID tenantId);
    Page<Customer> findByTenantId(UUID tenantId, Pageable pageable);
    Page<Customer> findByTenantIdAndStatus(UUID tenantId, CustomerStatus status, Pageable pageable);
    List<Customer> findByTenantIdAndUserId(UUID tenantId, UUID userId);
}
