package com.fleetflow.identity;

import com.fleetflow.common.audit.AuditService;
import com.fleetflow.common.Errors;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EmailVerificationService {
    /** Minimum time between two verification emails for the same account. */
    private static final Duration COOLDOWN = Duration.ofSeconds(60);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final AppUserRepository users;
    private final EmailVerificationTokenRepository tokens;
    private final TenantRepository tenants;
    private final MailService mail;
    private final AuditService audit;
    private final EmailVerificationProperties props;

    public EmailVerificationService(AppUserRepository users, EmailVerificationTokenRepository tokens, TenantRepository tenants,
                                    MailService mail, AuditService audit, EmailVerificationProperties props) {
        this.users = users; this.tokens = tokens; this.tenants = tenants;
        this.mail = mail; this.audit = audit; this.props = props;
    }

    static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Creates a fresh one-time token (older unused ones are cancelled) and emails the link. Silent if verified or too soon. */
    @Transactional
    public void sendVerification(AppUser user) {
        if (user.isEmailVerified()) return;
        var last = tokens.findFirstByUserIdOrderByCreatedAtDesc(user.getId());
        if (last.isPresent() && last.get().getCreatedAt().isAfter(Instant.now().minus(COOLDOWN))) return;
        tokens.findByUserIdAndUsedAtIsNull(user.getId()).forEach(EmailVerificationToken::markUsed);

        byte[] raw = new byte[32];
        RANDOM.nextBytes(raw);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        tokens.save(new EmailVerificationToken(user.getId(), hash(token), Instant.now().plus(props.ttl())));
        mail.sendEmailVerification(user.getEmail(), user.getName(), props.linkTemplate().formatted(token));
        audit.record(null, user.getId(), "EMAIL_VERIFICATION_SENT", "User", user.getId(), null);
    }

    /** Always completes silently, so it cannot be used to discover which emails are registered. */
    @Transactional
    public void resend(String rawEmail) {
        users.findByEmail(AuthService.normalizeEmail(rawEmail))
                .filter(u -> u.getStatus() == UserStatus.ACTIVE)
                .filter(u -> !u.isEmailVerified())
                .ifPresent(this::sendVerification);
    }

    /** Consumes the emailed token: verifies the address and activates the workspaces this user owns. */
    @Transactional
    public void verify(String rawToken) {
        EmailVerificationToken token = tokens.findByTokenHash(hash(rawToken))
                .filter(EmailVerificationToken::isUsable)
                .orElseThrow(() -> new Errors.Conflict("The verification link is invalid or has expired"));
        AppUser user = users.findById(token.getUserId())
                .filter(u -> u.getStatus() == UserStatus.ACTIVE)
                .orElseThrow(() -> new Errors.Conflict("The verification link is invalid or has expired"));
        markVerified(user);
        tokens.findByUserIdAndUsedAtIsNull(user.getId()).forEach(EmailVerificationToken::markUsed);
        audit.record(null, user.getId(), "EMAIL_VERIFIED", "User", user.getId(), null);
    }

    /**
     * Records that this user owns the mailbox and activates any UNVERIFIED workspace they own. Called when they open
     * the verification link, accept an emailed invitation, or complete an emailed password reset.
     */
    @Transactional
    public void markVerified(AppUser user) {
        user.markEmailVerified(Instant.now());
        for (Tenant tenant : tenants.findUnverifiedOwnedBy(user.getId())) {
            tenant.setStatus(TenantStatus.ACTIVE);
            audit.record(tenant.getId(), user.getId(), "TENANT_ACTIVATED", "Tenant", tenant.getId(), "email verified");
        }
    }
}
