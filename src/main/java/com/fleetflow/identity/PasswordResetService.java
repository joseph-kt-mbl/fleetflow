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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PasswordResetService {
    /** Minimum time between two reset emails for the same account (basic abuse protection). */
    private static final Duration COOLDOWN = Duration.ofSeconds(60);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final AppUserRepository users;
    private final PasswordResetTokenRepository tokens;
    private final PasswordEncoder encoder;
    private final MailService mail;
    private final AuditService audit;
    private final PasswordResetProperties props;
    private final SessionService sessionService;
    private final EmailVerificationService emailVerification;

    public PasswordResetService(AppUserRepository users, PasswordResetTokenRepository tokens, PasswordEncoder encoder,
                                MailService mail, AuditService audit, PasswordResetProperties props,
                                SessionService sessionService, EmailVerificationService emailVerification) {
        this.users = users; this.tokens = tokens; this.encoder = encoder;
        this.mail = mail; this.audit = audit; this.props = props; this.sessionService = sessionService; this.emailVerification = emailVerification;
    }

    static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * Always completes silently, whether or not the email belongs to an account, so the endpoint cannot be
     * used to discover which emails are registered.
     */
    @Transactional
    public void requestReset(String rawEmail) {
        users.findByEmail(AuthService.normalizeEmail(rawEmail))
                .filter(u -> u.getStatus() == UserStatus.ACTIVE)
                .ifPresent(user -> {
                    var last = tokens.findFirstByUserIdOrderByCreatedAtDesc(user.getId());
                    if (last.isPresent() && last.get().getCreatedAt().isAfter(Instant.now().minus(COOLDOWN))) {
                        return; // too soon after the previous request
                    }
                    tokens.findByUserIdAndUsedAtIsNull(user.getId()).forEach(PasswordResetToken::markUsed);

                    byte[] raw = new byte[32];
                    RANDOM.nextBytes(raw);
                    String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
                    tokens.save(new PasswordResetToken(user.getId(), hash(token), Instant.now().plus(props.ttl())));

                    mail.sendPasswordReset(user.getEmail(), user.getName(), props.linkTemplate().formatted(token));
                    audit.record(null, user.getId(), "PASSWORD_RESET_REQUESTED", "User", user.getId(), null);
                });
    }

    /** Validates the one-time token, sets the new password and invalidates every earlier session. */
    @Transactional
    public void reset(String rawToken, String newPassword) {
        PasswordResetToken token = tokens.findByTokenHash(hash(rawToken))
                .filter(PasswordResetToken::isUsable)
                .orElseThrow(() -> new Errors.Conflict("The reset link is invalid or has expired"));
        AppUser user = users.findById(token.getUserId())
                .filter(u -> u.getStatus() == UserStatus.ACTIVE)
                .orElseThrow(() -> new Errors.Conflict("The reset link is invalid or has expired"));

        user.changePassword(encoder.encode(newPassword));
        sessionService.revokeAll(user.getId()); // every session, access token and refresh token dies
        emailVerification.markVerified(user);   // the link only reached the mailbox owner
        tokens.findByUserIdAndUsedAtIsNull(user.getId()).forEach(PasswordResetToken::markUsed); // includes this one
        audit.record(null, user.getId(), "PASSWORD_RESET_COMPLETED", "User", user.getId(), null);
    }
}
