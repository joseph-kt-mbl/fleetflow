package com.fleetflow.identity;

import java.util.Locale;

import org.springframework.stereotype.Service;

import com.fleetflow.common.Errors;

/**
 * One email address may belong to at most one FleetFlow user, whether it is stored as a primary
 * app_users.email or as a verified OAuth provider email. The same user may use the same email as both.
 */
@Service
public class EmailOwnershipGuard {

    private final AppUserRepository users;
    private final OAuthAccountRepository oauthAccounts;

    public EmailOwnershipGuard(AppUserRepository users, OAuthAccountRepository oauthAccounts) {
        this.users = users;
        this.oauthAccounts = oauthAccounts;
    }

    /** ownerUserId == null means a new user is being created, so no existing owner is allowed. */
    public void assertEmailAvailable(String rawEmail, java.util.UUID ownerUserId) {
        String email = normalize(rawEmail);
        if (email == null) return;

        users.findByEmail(email)
                .filter(u -> !u.getId().equals(ownerUserId))
                .ifPresent(u -> {
                    throw new Errors.OAuthEmailConflict(
                            "That email is already the primary sign-in email for another FleetFlow account");
                });

        oauthAccounts.findByProviderEmail(email)
                .filter(a -> !a.getUser().getId().equals(ownerUserId))
                .ifPresent(a -> {
                    throw new Errors.OAuthEmailConflict(
                            "That email is already linked to another FleetFlow account");
                });
    }

    private static String normalize(String rawEmail) {
        if (rawEmail == null || rawEmail.isBlank()) return null;
        return rawEmail.trim().toLowerCase(Locale.ROOT);
    }
}
