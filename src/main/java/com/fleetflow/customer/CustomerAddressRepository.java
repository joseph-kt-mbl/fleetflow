package com.fleetflow.customer;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerAddressRepository extends JpaRepository<CustomerAddress, UUID> {
    List<CustomerAddress> findByTenantIdAndCustomerIdOrderByCreatedAtAsc(UUID tenantId, UUID customerId);
    List<CustomerAddress> findByTenantIdAndCustomerIdAndActiveTrueOrderByCreatedAtAsc(UUID tenantId, UUID customerId);
    Optional<CustomerAddress> findByIdAndTenantIdAndCustomerId(UUID id, UUID tenantId, UUID customerId);
}
