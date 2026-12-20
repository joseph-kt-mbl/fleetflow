package com.fleetflow.identity;

import com.fleetflow.common.audit.AuditService;
import com.fleetflow.common.Errors;
import com.fleetflow.identity.IdentityDtos.MembershipUpdate;
import com.fleetflow.security.CurrentUser;
import com.fleetflow.security.Role;
import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MembershipService {
    private final MembershipRepository memberships;
    private final AppUserRepository users;
    private final AuditService audit;
    private final ApplicationEventPublisher events;

    public MembershipService(MembershipRepository memberships, AppUserRepository users, AuditService audit,
                             ApplicationEventPublisher events) {
        this.memberships = memberships; this.users = users; this.audit = audit; this.events = events;
    }

    /** Prevents privilege escalation: only an owner can grant the owner role. */
    public static void assertCanAssign(Role assigner, Role target) {
        if (target == Role.COMPANY_OWNER && assigner != Role.COMPANY_OWNER) {
            throw new AccessDeniedException("Only a company owner can grant the owner role");
        }
    }

    @Transactional(readOnly = true)
    public List<MemberView> list(CurrentUser me) { return memberships.listViews(me.tenantId()); }

    @Transactional(readOnly = true)
    public boolean isActiveMember(UUID tenantId, UUID userId) {
        return memberships.findByUserIdAndTenantId(userId, tenantId)
                .map(m -> m.getStatus() == MembershipStatus.ACTIVE).orElse(false);
    }

    /** FR-IAM-05 / FR-IAM-07: assign roles, suspend or reactivate memberships (history is preserved). */
    @Transactional
    public MemberView update(CurrentUser me, UUID membershipId, MembershipUpdate req) {
        Membership m = memberships.findByIdAndTenantId(membershipId, me.tenantId())
                .orElseThrow(() -> new Errors.NotFound("Membership not found"));
        if (m.getUserId().equals(me.userId())) throw new Errors.BusinessRule("You cannot change your own membership");
        if (m.getRole() == Role.COMPANY_OWNER && me.role() != Role.COMPANY_OWNER) {
            throw new AccessDeniedException("Only a company owner can modify an owner");
        }
        if (req.role() != null) {
            assertCanAssign(me.role(), req.role());
            m.setRole(req.role());
        }
        if (req.status() != null) m.setStatus(req.status());
        audit.record(me.tenantId(), me.userId(), "MEMBERSHIP_UPDATED", "Membership", m.getId(),
                "role=" + m.getRole() + ", status=" + m.getStatus());
        AppUser u = users.findById(m.getUserId()).orElseThrow();
        if (m.getRole() == Role.DRIVER && m.getStatus() == MembershipStatus.ACTIVE) {
            // Fleet provisions the driver record if the member does not have one yet (idempotent).
            events.publishEvent(new MembershipActivated(me.tenantId(), u.getId(), u.getEmail(), u.getName(), Role.DRIVER));
        }
        return new MemberView(m.getId(), m.getUserId(), u.getEmail(), u.getName(), m.getRole(), m.getStatus());
    }
}
