package com.fleetflow.identity;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fleetflow.common.Errors;
import com.fleetflow.common.audit.AuditService;

@Service
public class OAuthAccountLinkService {

    public static final int LINK_INTENT_LIFETIME_SECONDS = 300;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final OAuthAccountRepository oauthAccounts;
    private final OAuthLinkIntentRepository intents;
    private final AppUserRepository users;
    private final AuditService audit;
    private final EmailOwnershipGuard emailGuard;

    public OAuthAccountLinkService(OAuthAccountRepository oauthAccounts,
                                   OAuthLinkIntentRepository intents,
                                   AppUserRepository users,
                                   AuditService audit,
                                   EmailOwnershipGuard emailGuard) {
        this.oauthAccounts = oauthAccounts;
        this.intents = intents;
        this.users = users;
        this.audit = audit;
        this.emailGuard = emailGuard;
    }

    @Transactional
    public String startLink(UUID userId, OAuthProvider provider) {
        AppUser user = users.findById(userId).orElseThrow(() -> new Errors.NotFound("User not found"));
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new Errors.Conflict("Account is not active");
        }
        intents.deletePendingForUser(userId, provider);

        byte[] randomBytes = new byte[32];
        RANDOM.nextBytes(randomBytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);

        intents.save(new OAuthLinkIntent(
                user,
                provider,
                hash(rawToken),
                Instant.now().plusSeconds(LINK_INTENT_LIFETIME_SECONDS)));
        return rawToken;
    }

    @Transactional
    public AppUser consumeLinkToken(String rawToken, OAuthProvider provider, String providerSubject, String providerEmail) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new Errors.Unauthorized("Link request expired or is invalid");
        }
        String tokenHash = hash(rawToken);
        OAuthLinkIntent intent = intents.findByTokenHash(tokenHash)
                .orElseThrow(() -> new Errors.Unauthorized("Link request expired or is invalid"));

        if (intent.getProvider() != provider) {
            throw new Errors.Unauthorized("Link request expired or is invalid");
        }
        if (intents.consumeIfValid(tokenHash, Instant.now()) != 1) {
            throw new Errors.Unauthorized("Link request expired or is invalid");
        }

        AppUser user = intent.getUser();
        if (user.getStatus() != UserStatus.ACTIVE) {
            throw new Errors.Conflict("Account is not active");
        }
        linkVerifiedSubject(user, provider, providerSubject, providerEmail);
        return user;
    }

    @Transactional
    public void linkVerifiedSubject(AppUser user, OAuthProvider provider, String providerSubject, String providerEmail) {
        if (providerSubject == null || providerSubject.isBlank()) {
            throw new Errors.Conflict("Google did not return a verified account identifier");
        }
        String subject = providerSubject.trim();
        String email = normalizeEmail(providerEmail);
        emailGuard.assertEmailAvailableForWrite(email, user.getId());

        OAuthAccount existingForSubject = oauthAccounts.findByProviderAndProviderSubject(provider, subject).orElse(null);
        if (existingForSubject != null) {
            if (!existingForSubject.getUser().getId().equals(user.getId())) {
                throw new Errors.Conflict("This Google account is already linked to another FleetFlow account");
            }
            if (email != null && !email.equals(existingForSubject.getProviderEmail())) {
                existingForSubject.setProviderEmail(email);
            }
            return;
        }

        OAuthAccount existingForUser = oauthAccounts.findByUser_IdAndProvider(user.getId(), provider).orElse(null);
        if (existingForUser != null) {
            if (existingForUser.getProviderSubject().equals(subject)) {
                return;
            }
            throw new Errors.Conflict("A different Google account is already linked to this account");
        }

        try {
            oauthAccounts.saveAndFlush(new OAuthAccount(user, provider, subject, email));
        } catch (DataIntegrityViolationException e) {
            OAuthAccount raced = oauthAccounts.findByProviderAndProviderSubject(provider, subject).orElse(null);
            if (raced != null && raced.getUser().getId().equals(user.getId())) {
                return;
            }
            throw new Errors.Conflict("This Google account is already linked");
        }
        audit.record(null, user.getId(), "OAUTH_ACCOUNT_LINKED", "AppUser", user.getId(), provider.name());
    }

    private static String hash(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is unavailable", e);
        }
    }

    private static String normalizeEmail(String email) {
        if (email == null || email.isBlank()) return null;
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
