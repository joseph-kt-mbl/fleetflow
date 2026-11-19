package com.fleetflow.identity;

import com.fleetflow.audit.AuditService;
import com.fleetflow.common.Errors;
import com.fleetflow.common.SequenceService;
import com.fleetflow.identity.IdentityDtos.LoginRequest;
import com.fleetflow.identity.IdentityDtos.LoginResponse;
import com.fleetflow.identity.IdentityDtos.MeResponse;
import com.fleetflow.identity.IdentityDtos.RegisterCompanyRequest;
import com.fleetflow.security.CurrentUser;
import com.fleetflow.security.JwtService;
import com.fleetflow.security.Role;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private final AppUserRepository users;
    private final TenantRepository tenants;
    private final MembershipRepository memberships;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final SequenceService sequences;
    private final AuditService audit;

    public AuthService(AppUserRepository users, TenantRepository tenants, MembershipRepository memberships,
                       PasswordEncoder encoder, JwtService jwt, SequenceService sequences, AuditService audit) {
        this.users = users; this.tenants = tenants; this.memberships = memberships;
        this.encoder = encoder; this.jwt = jwt; this.sequences = sequences; this.audit = audit;
    }

    public static String normalizeEmail(String email) { return email.trim().toLowerCase(Locale.ROOT); }

    /** UC-01: creates tenant + owner membership atomically (all or nothing). */
    @Transactional
    public LoginResponse registerCompany(RegisterCompanyRequest r) {
        String email = normalizeEmail(r.ownerEmail());
        AppUser user = users.findByEmail(email).map(existing -> {
            if (!encoder.matches(r.password(), existing.getPasswordHash())) {
                throw new Errors.Conflict("An account with this email already exists; use its password to create a workspace");
            }
            return existing;
        }).orElseGet(() -> users.save(new AppUser(email, r.ownerName().trim(), encoder.encode(r.password()), false)));

        Tenant tenant = tenants.save(new Tenant(r.companyName().trim(), r.contactEmail(), r.contactPhone()));
        sequences.initFor(tenant.getId());
        memberships.save(new Membership(tenant.getId(), user.getId(), Role.COMPANY_OWNER));
        audit.record(tenant.getId(), user.getId(), "TENANT_CREATED", "Tenant", tenant.getId(), tenant.getName());
        return loginFor(user, tenant.getId());
    }

    /** UC-02: authenticate and (if possible) establish the tenant context. */
    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest r) {
        AppUser user = users.findByEmail(normalizeEmail(r.email()))
                .filter(u -> u.getStatus() == UserStatus.ACTIVE)
                .filter(u -> encoder.matches(r.password(), u.getPasswordHash()))
                .orElseThrow(() -> new Errors.Unauthorized("Invalid credentials"));
        List<MemberOf> mine = memberships.activeFor(user.getId());
        UUID chosen = r.tenantId() != null ? r.tenantId() : (mine.size() == 1 ? mine.get(0).tenantId() : null);
        if (mine.isEmpty() && !user.isPlatformAdmin()) {
            throw new AccessDeniedException("No active workspace membership");
        }
        return issue(user, chosen, mine);
    }

    @Transactional(readOnly = true)
    public LoginResponse selectTenant(CurrentUser me, UUID tenantId) {
        AppUser user = users.findById(me.userId()).orElseThrow(() -> new Errors.Unauthorized("Unknown user"));
        if (user.getStatus() != UserStatus.ACTIVE) throw new Errors.Unauthorized("Account disabled");
        return issue(user, tenantId, memberships.activeFor(user.getId()));
    }

    /** Used after accepting an invitation / registering. */
    @Transactional(readOnly = true)
    public LoginResponse loginFor(AppUser user, UUID tenantId) {
        return issue(user, tenantId, memberships.activeFor(user.getId()));
    }

    private LoginResponse issue(AppUser user, UUID tenantId, List<MemberOf> mine) {
        Role role = null;
        if (tenantId != null) {
            role = mine.stream().filter(m -> m.tenantId().equals(tenantId)).findFirst()
                    .orElseThrow(() -> new AccessDeniedException("No active membership in this workspace")).role();
        }
        // Platform privileges and tenant access are deliberately mutually exclusive in one token.
        boolean platform = user.isPlatformAdmin() && tenantId == null;
        String token = jwt.issue(user.getId(), tenantId, role, platform);
        return new LoginResponse(token, "Bearer", jwt.ttlSeconds(), tenantId, role, platform, mine);
    }

    @Transactional(readOnly = true)
    public MeResponse me(CurrentUser me) {
        AppUser u = users.findById(me.userId()).orElseThrow(() -> new Errors.NotFound("User not found"));
        return new MeResponse(u.getId(), u.getEmail(), u.getName(), me.tenantId(), me.role(), me.platformAdmin());
    }

    @Transactional(readOnly = true)
    public List<MemberOf> myWorkspaces(CurrentUser me) { return memberships.activeFor(me.userId()); }
}
