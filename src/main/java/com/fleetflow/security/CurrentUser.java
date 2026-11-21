package com.fleetflow.security;

import com.fleetflow.common.Errors;
import java.util.UUID;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

/** Trusted security context derived from the validated JWT; the tenant never comes from request input. */
public record CurrentUser(UUID userId, UUID tenantId, Role role, boolean platformAdmin, UUID sessionId) {

    public static CurrentUser get() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof Jwt jwt)) {
            throw new AuthenticationCredentialsNotFoundException("Not authenticated");
        }
        String tenant = jwt.getClaimAsString("tenant");
        String role = jwt.getClaimAsString("role");
        String sid = jwt.getClaimAsString("sid");
        return new CurrentUser(
                UUID.fromString(jwt.getSubject()),
                tenant == null ? null : UUID.fromString(tenant),
                role == null ? null : Role.valueOf(role),
                Boolean.TRUE.equals(jwt.getClaimAsBoolean("platform")),
                sid == null ? null : UUID.fromString(sid));
    }

    /** Current user with a mandatory active tenant workspace. */
    public static CurrentUser require() {
        CurrentUser user = get();
        if (user.tenantId() == null) {
            throw new Errors.TenantContextRequired();
        }
        return user;
    }
}
