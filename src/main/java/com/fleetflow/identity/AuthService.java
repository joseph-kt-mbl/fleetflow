package com.fleetflow.identity;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fleetflow.common.Errors;
import com.fleetflow.common.SequenceService;
import com.fleetflow.common.audit.AuditService;
import com.fleetflow.identity.IdentityDtos.LoginRequest;
import com.fleetflow.identity.IdentityDtos.LoginResponse;
import com.fleetflow.identity.IdentityDtos.MeResponse;
import com.fleetflow.identity.IdentityDtos.RegisterCompanyRequest;
import com.fleetflow.security.CurrentUser;
import com.fleetflow.security.JwtService;
import com.fleetflow.security.Role;

@Service
public class AuthService {
    private final AppUserRepository users;
    private final TenantRepository tenants;
    private final MembershipRepository memberships;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final SequenceService sequences;
    private final AuditService audit;
    private final SessionService sessionService;
    private final AuthSessionRepository sessions;
    private final RefreshTokenRepository refreshTokens;
    private final SessionProperties sessionProps;
    private final EmailVerificationService emailVerification;
    private final EmailVerificationProperties verificationProps;
    private final OAuthLoginGrantService oauthLoginGrants;
    private final OAuthAccountRepository oauthAccounts;
    private final EmailOwnershipGuard emailGuard;

    /** Result of a registration: either tokens (workspace active) or a pending-verification notice (login == null). */
    public record RegistrationOutcome(LoginResponse login, UUID tenantId, String email) {}

    public AuthService(AppUserRepository users, TenantRepository tenants, MembershipRepository memberships,
                       PasswordEncoder encoder, JwtService jwt, OAuthLoginGrantService oauthLoginGrants,
                       OAuthAccountRepository oauthAccounts, EmailOwnershipGuard emailGuard,
                       SequenceService sequences, AuditService audit,
                       SessionService sessionService, AuthSessionRepository sessions,
                       RefreshTokenRepository refreshTokens, SessionProperties sessionProps,
                       EmailVerificationService emailVerification, EmailVerificationProperties verificationProps) {
        this.users = users; this.tenants = tenants; this.memberships = memberships;
        this.encoder = encoder; this.jwt = jwt; this.oauthLoginGrants = oauthLoginGrants;
        this.oauthAccounts = oauthAccounts; this.emailGuard = emailGuard;
        this.sequences = sequences; this.audit = audit;
        this.sessionService = sessionService; this.sessions = sessions;
        this.refreshTokens = refreshTokens; this.sessionProps = sessionProps;
        this.emailVerification = emailVerification; this.verificationProps = verificationProps;
    }

    public static String normalizeEmail(String email) { return email.trim().toLowerCase(Locale.ROOT); }

    /**
     * UC-01: creates tenant + owner membership atomically (all or nothing). When email verification is required and the
     * owner's address is not verified yet, the workspace is created UNVERIFIED, a verification email is sent and no
     * tokens are issued; it becomes ACTIVE when the owner opens the emailed link.
     */
    @Transactional
    public RegistrationOutcome registerCompany(RegisterCompanyRequest r) {
        String email = normalizeEmail(r.ownerEmail());
        AppUser user = users.findByEmail(email).map(existing -> {
            if (!encoder.matches(r.password(), existing.getPasswordHash())) {
                throw new Errors.Conflict("An account with this email already exists; use its password to create a workspace");
            }
            return existing;
        }).orElseGet(() -> {
            emailGuard.assertEmailAvailableForWrite(email, null);
            return users.save(new AppUser(email, r.ownerName().trim(), encoder.encode(r.password()), false));
        });

        boolean needsVerification = verificationProps.required() && !user.isEmailVerified();
        Tenant tenant = new Tenant(r.companyName().trim(), r.contactEmail(), r.contactPhone());
        if (needsVerification) tenant.setStatus(TenantStatus.UNVERIFIED);
        tenant = tenants.save(tenant);
        sequences.initFor(tenant.getId());
        memberships.save(new Membership(tenant.getId(), user.getId(), Role.COMPANY_OWNER));
        audit.record(tenant.getId(), user.getId(), "TENANT_CREATED", "Tenant", tenant.getId(), tenant.getName());

        if (needsVerification) {
            emailVerification.sendVerification(user);
            return new RegistrationOutcome(null, tenant.getId(), email);
        }
        return new RegistrationOutcome(loginFor(user, tenant.getId()), tenant.getId(), email);
    }
    @Transactional
    public LoginResponse registerCompanyWithGoogle(
            IdentityDtos.GoogleRegisterCompanyRequest r,
            String googleSubject,
            String googleEmail
    ) {
        String email = normalizeEmail(googleEmail);

        if (users.findByEmail(email).isPresent()) {
            throw new Errors.Conflict(
                    "An account with this email already exists. Please sign in instead."
            );
        }
        emailGuard.assertEmailAvailableForWrite(email, null);

        if (oauthAccounts.findByProviderAndProviderSubject(
                OAuthProvider.GOOGLE, googleSubject).isPresent()) {
            throw new Errors.Conflict("This Google account is already registered.");
        }

        AppUser user = new AppUser(
                email,
                r.ownerName().trim(),
                null,
                false
        );
        user.markEmailVerified(Instant.now());
        user = users.save(user);

        oauthAccounts.save(new OAuthAccount(
                user,
                OAuthProvider.GOOGLE,
                googleSubject,
                email
        ));

        Tenant tenant = new Tenant(
                r.companyName().trim(),
                r.contactEmail(),
                r.contactPhone()
        );
        tenant = tenants.save(tenant);

        sequences.initFor(tenant.getId());
        memberships.save(new Membership(
                tenant.getId(),
                user.getId(),
                Role.COMPANY_OWNER
        ));

        audit.record(
                tenant.getId(),
                user.getId(),
                "TENANT_CREATED",
                "Tenant",
                tenant.getId(),
                tenant.getName()
        );

        return loginFor(user, tenant.getId());
    }

    /** UC-02: authenticate and (if possible) establish the tenant context. Starts a new session. */
    @Transactional
    public LoginResponse login(LoginRequest r) {
        AppUser user = users.findByEmail(normalizeEmail(r.email()))
                .filter(u -> u.getStatus() == UserStatus.ACTIVE)
                .filter(u -> u.getPasswordHash() != null)
                .filter(u -> encoder.matches(r.password(), u.getPasswordHash()))
                .orElseThrow(() -> new Errors.Unauthorized("Invalid credentials"));
        List<MemberOf> mine = memberships.activeFor(user.getId());
        UUID chosen = r.tenantId() != null ? r.tenantId() : (mine.size() == 1 ? mine.get(0).tenantId() : null);
        if (mine.isEmpty() && !user.isPlatformAdmin()) {
            if (!tenants.findUnverifiedOwnedBy(user.getId()).isEmpty()) throw new Errors.EmailNotVerified();
            throw new AccessDeniedException("No active workspace membership");
        }
        return issue(user, chosen, mine);
    }

    /** Switch workspace: starts a new session for the chosen tenant and ends the current one. */
    @Transactional
    public LoginResponse selectTenant(CurrentUser me, UUID tenantId) {
        AppUser user = users.findById(me.userId()).orElseThrow(() -> new Errors.Unauthorized("Unknown user"));
        if (user.getStatus() != UserStatus.ACTIVE) throw new Errors.Unauthorized("Account disabled");
        LoginResponse response = issue(user, tenantId, memberships.activeFor(user.getId()));
        if (me.sessionId() != null) sessionService.revoke(me.sessionId());
        return response;
    }

    /** Used after accepting an invitation / registering. */
    @Transactional
    public LoginResponse loginFor(AppUser user, UUID tenantId) {
        return issue(user, tenantId, memberships.activeFor(user.getId()));
    }

    /**
     * Exchanges a refresh token for a new access token and a NEW refresh token (rotation).
     * Re-validates the account, the password-change marker and the workspace membership.
     * Reusing an already-used token after the grace window revokes the whole session (theft detection).
     * noRollbackFor: the revocations done before throwing must be committed.
     */
    @Transactional(noRollbackFor = Errors.Unauthorized.class)
    public LoginResponse refresh(String rawToken) {
        Instant now = Instant.now();
        RefreshToken token = refreshTokens.findForUpdate(SessionService.hash(rawToken))
                .orElseThrow(() -> new Errors.Unauthorized("Invalid refresh token"));
        AuthSession session = sessions.findById(token.getSessionId())
                .orElseThrow(() -> new Errors.Unauthorized("Invalid refresh token"));
        if (!session.isActive(now)) throw new Errors.Unauthorized("Session is no longer valid; sign in again");

        if (token.getUsedAt() != null) {
            if (token.getUsedAt().isAfter(now.minus(sessionProps.reuseGrace()))) {
                throw new Errors.Unauthorized("Refresh token was already used; retry with the newest token");
            }
            session.revoke(now);
            audit.record(session.getTenantId(), session.getUserId(), "REFRESH_TOKEN_REUSE_DETECTED", "Session", session.getId(), null);
            throw new Errors.Unauthorized("Session is no longer valid; sign in again");
        }
        if (!token.getExpiresAt().isAfter(now)) throw new Errors.Unauthorized("Refresh token expired; sign in again");

        AppUser user = users.findById(session.getUserId()).filter(u -> u.getStatus() == UserStatus.ACTIVE).orElse(null);
        if (user == null || (user.getPasswordChangedAt() != null && session.getCreatedAt().isBefore(user.getPasswordChangedAt()))) {
            session.revoke(now);
            throw new Errors.Unauthorized("Session is no longer valid; sign in again");
        }

        List<MemberOf> mine = memberships.activeFor(user.getId());
        UUID tenantId = session.getTenantId();
        Role role = null;
        if (tenantId != null) {
            role = mine.stream().filter(m -> m.tenantId().equals(tenantId)).map(MemberOf::role).findFirst().orElse(null);
            if (role == null) {
                session.revoke(now);
                throw new Errors.Unauthorized("Workspace is no longer available; sign in again");
            }
        }
        String newRefresh = sessionService.rotate(token, session, now);
        return build(user.getId(), tenantId, role, user.isPlatformAdmin() && tenantId == null,
                session.getId(), newRefresh, mine);
    }

    /** Ends the session that owns this refresh token (idempotent; unknown tokens are ignored). */
    @Transactional
    public void logout(String refreshToken) { sessionService.revokeByRefreshToken(refreshToken); }

    @Transactional
    public void logoutSession(UUID sessionId) { sessionService.revoke(sessionId); }

    /** "Sign out everywhere". */
    @Transactional
    public void logoutAll(CurrentUser me) { sessionService.revokeAll(me.userId()); }

    private LoginResponse issue(AppUser user, UUID tenantId, List<MemberOf> mine) {
        Role role = null;
        if (tenantId != null) {
            role = mine.stream().filter(m -> m.tenantId().equals(tenantId)).findFirst()
                    .orElseThrow(() -> new AccessDeniedException("No active membership in this workspace")).role();
        }
        // Platform privileges and tenant access are deliberately mutually exclusive in one token.
        boolean platform = user.isPlatformAdmin() && tenantId == null;
        SessionService.Started started = sessionService.start(user.getId(), tenantId);
        return build(user.getId(), tenantId, role, platform, started.sessionId(), started.refreshToken(), mine);
    }

    private LoginResponse build(UUID userId, UUID tenantId, Role role, boolean platform, UUID sessionId,
                                String refreshToken, List<MemberOf> mine) {
        String access = jwt.issue(userId, tenantId, role, platform, sessionId);
        return new LoginResponse(access, refreshToken, "Bearer", jwt.ttlSeconds(), tenantId, role, platform, mine);
    }

    @Transactional(readOnly = true)
    public MeResponse me(CurrentUser me) {
        AppUser u = users.findById(me.userId()).orElseThrow(() -> new Errors.NotFound("User not found"));
        return new MeResponse(u.getId(), u.getEmail(), u.getName(), me.tenantId(), me.role(), me.platformAdmin());
    }

    @Transactional(readOnly = true)
    public List<MemberOf> myWorkspaces(CurrentUser me) { return memberships.activeFor(me.userId()); }

    @Transactional
    public LoginResponse exchangeOAuthCode(String code) {
        AppUser user = oauthLoginGrants.consume(code)
                .filter(u -> u.getStatus() == UserStatus.ACTIVE)
                .orElseThrow(() -> new Errors.Unauthorized("Invalid or expired OAuth code"));

        List<MemberOf> mine = memberships.activeFor(user.getId());
        UUID chosen = mine.size() == 1 ? mine.get(0).tenantId() : null;
        if (mine.isEmpty() && !user.isPlatformAdmin()) {
            if (!tenants.findUnverifiedOwnedBy(user.getId()).isEmpty()) throw new Errors.EmailNotVerified();
            throw new AccessDeniedException("No active workspace membership");
        }
        return issue(user, chosen, mine);
    }
}
