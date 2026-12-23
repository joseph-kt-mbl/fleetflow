package com.fleetflow.identity;

import com.fleetflow.common.audit.AuditService;
import com.fleetflow.common.Errors;
import com.fleetflow.common.PageResponse;
import com.fleetflow.identity.IdentityDtos.AcceptInvitationRequest;
import com.fleetflow.identity.IdentityDtos.InvitationCreated;
import com.fleetflow.identity.IdentityDtos.InvitationView;
import com.fleetflow.identity.IdentityDtos.InviteRequest;
import com.fleetflow.identity.IdentityDtos.LoginResponse;
import com.fleetflow.security.CurrentUser;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InvitationService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Duration TTL = Duration.ofDays(7);

    private final InvitationRepository invitations;
    private final MembershipRepository memberships;
    private final TenantRepository tenants;
    private final AppUserRepository users;
    private final PasswordEncoder encoder;
    private final AuthService auth;
    private final AuditService audit;
    private final MailService mail;
    private final InvitationProperties props;
    private final EmailVerificationService emailVerification;
    private final ApplicationEventPublisher events;
    private final EmailOwnershipGuard emailGuard;

    public InvitationService(InvitationRepository invitations, MembershipRepository memberships, TenantRepository tenants,
                             AppUserRepository users, PasswordEncoder encoder, AuthService auth, AuditService audit,
                             MailService mail, InvitationProperties props, EmailVerificationService emailVerification,
                             ApplicationEventPublisher events, EmailOwnershipGuard emailGuard) {
        this.invitations = invitations; this.memberships = memberships; this.tenants = tenants;
        this.users = users; this.encoder = encoder; this.auth = auth; this.audit = audit;
        this.mail = mail; this.props = props; this.emailVerification = emailVerification; this.events = events;
        this.emailGuard = emailGuard;
    }

    static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** UC-03 step 1-4. */
    @Transactional
    public InvitationCreated invite(CurrentUser me, InviteRequest r) {
        MembershipService.assertCanAssign(me.role(), r.role());
        String email = AuthService.normalizeEmail(r.email());
        if (memberships.countActiveByEmail(me.tenantId(), email) > 0) {
            throw new Errors.Conflict("This user is already an active member of the company");
        }
        byte[] raw = new byte[32];
        RANDOM.nextBytes(raw);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        Invitation inv = invitations.save(new Invitation(me.tenantId(), email, r.role(), hash(token),
                Instant.now().plus(TTL), me.userId()));
        audit.record(me.tenantId(), me.userId(), "MEMBER_INVITED", "Invitation", inv.getId(), email + " as " + r.role());

        String inviter = users.findById(me.userId()).map(AppUser::getName).orElse("A colleague");
        String company = tenants.findById(me.tenantId()).map(Tenant::getName).orElse("a company");
        mail.sendInvitation(email, inviter, company, props.linkTemplate().formatted(token));
        // the token is only echoed to the inviter in development; otherwise only the mailbox owner can accept
        return new InvitationCreated(inv.getId(), email, r.role(), inv.getExpiresAt(), props.exposeToken() ? token : null);
    }

    @Transactional(readOnly = true)
    public PageResponse<InvitationView> list(CurrentUser me, int page, int size) {
        return PageResponse.of(invitations.findByTenantId(me.tenantId(),
                        PageResponse.pageable(page, size, Sort.by(Sort.Direction.DESC, "createdAt"))),
                i -> new InvitationView(i.getId(), i.getEmail(), i.getRole(), i.getStatus(), i.getExpiresAt(), i.getCreatedAt()));
    }

    @Transactional
    public void revoke(CurrentUser me, UUID id) {
        Invitation inv = invitations.findByIdAndTenantId(id, me.tenantId())
                .orElseThrow(() -> new Errors.NotFound("Invitation not found"));
        if (inv.getStatus() != InvitationStatus.PENDING) throw new Errors.Conflict("Invitation is no longer pending");
        inv.setStatus(InvitationStatus.REVOKED);
        audit.record(me.tenantId(), me.userId(), "INVITATION_REVOKED", "Invitation", id, inv.getEmail());
    }

    /** UC-03 step 5-6: public endpoint, authorised by possession of the one-time token. */
    @Transactional
    public LoginResponse accept(AcceptInvitationRequest r) {
        Invitation inv = usable(r.token());
        Tenant tenant = tenants.findById(inv.getTenantId()).filter(t -> t.getStatus() == TenantStatus.ACTIVE)
                .orElseThrow(() -> new Errors.Conflict("Invitation is invalid or expired"));

        AppUser user = users.findByEmail(inv.getEmail()).map(existing -> {
            if (!encoder.matches(r.password(), existing.getPasswordHash())) {
                throw new Errors.Unauthorized("Invalid credentials");
            }
            return existing;
        }).orElseGet(() -> {
            if (r.name() == null || r.name().isBlank()) throw new Errors.BusinessRule("name is required for a new account");
            emailGuard.assertEmailAvailableForWrite(inv.getEmail(), null);
            return users.save(new AppUser(inv.getEmail(), r.name().trim(), encoder.encode(r.password()), false));
        });

        // the token travelled only by email, so accepting it proves the invitee owns the mailbox
        if (!props.exposeToken()) emailVerification.markVerified(user);

        Membership m = memberships.findByUserIdAndTenantId(user.getId(), tenant.getId()).orElse(null);
        if (m == null) {
            memberships.save(new Membership(tenant.getId(), user.getId(), inv.getRole()));
        } else {
            m.setRole(inv.getRole());
            m.setStatus(MembershipStatus.ACTIVE); // idempotent for duplicates
        }
        inv.setStatus(InvitationStatus.ACCEPTED);
        // Other modules provision their role-specific records (fleet creates the driver) in the same transaction.
        events.publishEvent(new MembershipActivated(tenant.getId(), user.getId(), user.getEmail(), user.getName(), inv.getRole()));
        audit.record(tenant.getId(), user.getId(), "INVITATION_ACCEPTED", "Invitation", inv.getId(), inv.getEmail());
        return auth.loginFor(user, tenant.getId());
    }

    @Transactional
    public void decline(String token) {
        Invitation inv = usable(token);
        inv.setStatus(InvitationStatus.DECLINED);
        audit.record(inv.getTenantId(), null, "INVITATION_DECLINED", "Invitation", inv.getId(), inv.getEmail());
    }

    private Invitation usable(String token) {
        Invitation inv = invitations.findByTokenHash(hash(token))
                .orElseThrow(() -> new Errors.Conflict("Invitation is invalid or expired"));
        if (!inv.isUsable()) throw new Errors.Conflict("Invitation is invalid or expired");
        return inv;
    }
}
