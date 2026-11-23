package com.fleetflow.customer;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerContactRepository extends JpaRepository<CustomerContact, UUID> {
    List<CustomerContact> findByTenantIdAndCustomerIdOrderByCreatedAtAsc(UUID tenantId, UUID customerId);
    Optional<CustomerContact> findByIdAndTenantIdAndCustomerId(UUID id, UUID tenantId, UUID customerId);
}
