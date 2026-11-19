package com.fleetflow.identity;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MembershipRepository extends JpaRepository<Membership, UUID> {
    Optional<Membership> findByUserIdAndTenantId(UUID userId, UUID tenantId);
    Optional<Membership> findByIdAndTenantId(UUID id, UUID tenantId);

    @Query("select new com.fleetflow.identity.MemberView(m.id, m.userId, u.email, u.name, m.role, m.status) "
            + "from Membership m, AppUser u where m.tenantId = :tenantId and u.id = m.userId order by u.email")
    List<MemberView> listViews(@Param("tenantId") UUID tenantId);

    @Query("select new com.fleetflow.identity.MemberOf(m.tenantId, t.name, m.role) from Membership m, Tenant t "
            + "where m.userId = :userId and t.id = m.tenantId "
            + "and m.status = com.fleetflow.identity.MembershipStatus.ACTIVE "
            + "and t.status = com.fleetflow.identity.TenantStatus.ACTIVE order by t.name")
    List<MemberOf> activeFor(@Param("userId") UUID userId);

    @Query("select count(m) from Membership m, AppUser u where m.tenantId = :tenantId and u.id = m.userId "
            + "and u.email = :email and m.status = com.fleetflow.identity.MembershipStatus.ACTIVE")
    long countActiveByEmail(@Param("tenantId") UUID tenantId, @Param("email") String email);
}
