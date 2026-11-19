package com.fleetflow.security;

import com.fleetflow.identity.AppUserRepository;
import com.fleetflow.identity.MembershipRepository;
import com.fleetflow.identity.MembershipStatus;
import com.fleetflow.identity.TenantRepository;
import com.fleetflow.identity.TenantStatus;
import com.fleetflow.identity.UserStatus;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Runs after JWT validation. On every request it re-verifies that:
 *  - the user account is active and the token was issued after the last password change/reset
 *    (so a password reset signs out every earlier session), and
 *  - for tenant-scoped tokens, the tenant is active, the membership is active and the role still matches
 *    (so suspension and role changes take effect immediately).
 * Not a Spring bean on purpose (it is added to the security chain only).
 */
public class TenantAccessFilter extends OncePerRequestFilter {
    private final AppUserRepository users;
    private final TenantRepository tenants;
    private final MembershipRepository memberships;

    public TenantAccessFilter(AppUserRepository users, TenantRepository tenants, MembershipRepository memberships) {
        this.users = users;
        this.tenants = tenants;
        this.memberships = memberships;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof Jwt jwt) {
            UUID userId = UUID.fromString(jwt.getSubject());

            boolean userOk = users.findById(userId).map(u -> {
                if (u.getStatus() != UserStatus.ACTIVE) return false;
                Instant changed = u.getPasswordChangedAt();
                // JWT "iat" has one-second precision, so compare at second precision
                return changed == null || jwt.getIssuedAt() == null
                        || !jwt.getIssuedAt().isBefore(changed.truncatedTo(ChronoUnit.SECONDS));
            }).orElse(false);
            if (!userOk) {
                reject(response, HttpServletResponse.SC_UNAUTHORIZED, "AUTHENTICATION_REQUIRED", "Session is no longer valid; sign in again");
                return;
            }

            if (jwt.getClaimAsString("tenant") != null) {
                UUID tenantId = UUID.fromString(jwt.getClaimAsString("tenant"));
                String role = jwt.getClaimAsString("role");
                boolean tenantActive = tenants.findById(tenantId)
                        .map(t -> t.getStatus() == TenantStatus.ACTIVE).orElse(false);
                boolean membershipOk = memberships.findByUserIdAndTenantId(userId, tenantId)
                        .map(m -> m.getStatus() == MembershipStatus.ACTIVE && m.getRole().name().equals(role))
                        .orElse(false);
                if (!tenantActive || !membershipOk) {
                    reject(response, HttpServletResponse.SC_FORBIDDEN, "ACCESS_DENIED", "Workspace or membership is not active; sign in again");
                    return;
                }
            }
        }
        chain.doFilter(request, response);
    }

    private static void reject(HttpServletResponse response, int status, String code, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.getWriter().write("{\"code\":\"" + code + "\",\"message\":\"" + message + "\"}");
    }
}
