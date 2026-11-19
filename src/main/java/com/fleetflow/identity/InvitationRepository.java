package com.fleetflow.identity;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InvitationRepository extends JpaRepository<Invitation, UUID> {
    Optional<Invitation> findByTokenHash(String tokenHash);
    Optional<Invitation> findByIdAndTenantId(UUID id, UUID tenantId);
    Page<Invitation> findByTenantId(UUID tenantId, Pageable pageable);
}
