
package com.fleetflow.identity;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OAuthLoginGrantService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final long GRANT_LIFETIME_SECONDS = 60;

    private final OAuthLoginGrantRepository grants;

    public OAuthLoginGrantService(OAuthLoginGrantRepository grants) {
        this.grants = grants;
    }

    @Transactional
    public String create(AppUser user) {
        byte[] randomBytes = new byte[32];
        RANDOM.nextBytes(randomBytes);

        String rawCode = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(randomBytes);

        String codeHash = hash(rawCode);

        grants.save(new OAuthLoginGrant(
                user,
                codeHash,
                Instant.now().plusSeconds(GRANT_LIFETIME_SECONDS)
        ));

        return rawCode;
    }

    @Transactional
    public Optional<AppUser> consume(String rawCode) {
        if (rawCode == null || rawCode.isBlank()) {
            return Optional.empty();
        }

        String codeHash = hash(rawCode);

        Optional<OAuthLoginGrant> grant =
                grants.findByCodeHash(codeHash);

        if (grant.isEmpty()) {
            return Optional.empty();
        }

        int consumed = grants.consumeIfValid(codeHash, Instant.now());

        if (consumed != 1) {
            return Optional.empty();
        }

        return Optional.of(grant.get().getUser());
    }

    private String hash(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));

            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is unavailable", e);
        }
    }
}
