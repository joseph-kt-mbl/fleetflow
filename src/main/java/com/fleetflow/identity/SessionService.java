package com.fleetflow.identity;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SessionService {
    private static final SecureRandom RANDOM = new SecureRandom();

    public record Started(UUID sessionId, String refreshToken) {}

    private final AuthSessionRepository sessions;
    private final RefreshTokenRepository tokens;
    private final SessionProperties props;

    public SessionService(AuthSessionRepository sessions, RefreshTokenRepository tokens, SessionProperties props) {
        this.sessions = sessions; this.tokens = tokens; this.props = props;
    }

    public static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String newToken() {
        byte[] raw = new byte[32];
        RANDOM.nextBytes(raw);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
    }

    private Instant tokenExpiry(Instant now, AuthSession session) {
        Instant expiry = now.plus(props.refreshTtl());
        return expiry.isAfter(session.getExpiresAt()) ? session.getExpiresAt() : expiry;
    }

    @Transactional
    public Started start(UUID userId, UUID tenantId) {
        Instant now = Instant.now();
        AuthSession session = sessions.save(new AuthSession(userId, tenantId, now.plus(props.absoluteTtl())));
        String raw = newToken();
        tokens.save(new RefreshToken(session.getId(), hash(raw), tokenExpiry(now, session)));
        return new Started(session.getId(), raw);
    }

    /** Marks the presented token as used and returns its single-use replacement. */
    @Transactional
    public String rotate(RefreshToken old, AuthSession session, Instant now) {
        old.markUsed(now);
        String raw = newToken();
        tokens.save(new RefreshToken(session.getId(), hash(raw), tokenExpiry(now, session)));
        return raw;
    }

    @Transactional
    public void revoke(UUID sessionId) {
        sessions.findById(sessionId).ifPresent(s -> s.revoke(Instant.now()));
    }

    @Transactional
    public void revokeByRefreshToken(String rawToken) {
        tokens.findByTokenHash(hash(rawToken))
                .flatMap(t -> sessions.findById(t.getSessionId()))
                .ifPresent(s -> s.revoke(Instant.now()));
    }

    @Transactional
    public void revokeAll(UUID userId) {
        sessions.revokeAllForUser(userId, Instant.now());
    }
}
