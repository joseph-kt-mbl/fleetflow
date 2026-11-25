package com.fleetflow.identity;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TenantRepository extends JpaRepository<Tenant, UUID> {

    /** Workspaces waiting for email verification whose OWNER is this user. */
    @Query("select t from Tenant t where t.status = com.fleetflow.identity.TenantStatus.UNVERIFIED and exists "
            + "(select m.id from Membership m where m.tenantId = t.id and m.userId = :userId "
            + "and m.role = com.fleetflow.security.Role.COMPANY_OWNER)")
    List<Tenant> findUnverifiedOwnedBy(@Param("userId") UUID userId);
}
