package com.fleetflow.identity;

import java.util.Locale;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.fleetflow.common.Errors;

import jakarta.persistence.EntityManager;

/**
 * One email address may belong to at most one FleetFlow user, whether it is stored as a primary
 * app_users.email or as a verified OAuth provider email. The same user may use the same email as both.
 */
@Service
public class EmailOwnershipGuard {

    private final AppUserRepository users;
    private final OAuthAccountRepository oauthAccounts;
    private final EntityManager entityManager;
    private volatile Boolean postgres;

    public EmailOwnershipGuard(AppUserRepository users, OAuthAccountRepository oauthAccounts, EntityManager entityManager) {
        this.users = users;
        this.oauthAccounts = oauthAccounts;
        this.entityManager = entityManager;
    }

    /** ownerUserId == null means a new user is being created, so no existing owner is allowed. */
    public void assertEmailAvailable(String rawEmail, UUID ownerUserId) {
        assertAvailable(normalize(rawEmail), ownerUserId);
    }

    /**
     * Write-path check. Serializes same-email identity writes on PostgreSQL so the cross-table
     * "same user allowed, different user rejected" rule cannot be broken by a concurrent check-then-insert.
     * Must be called inside a transaction (all current callers are @Transactional).
     */
    public void assertEmailAvailableForWrite(String rawEmail, UUID ownerUserId) {
        String email = normalize(rawEmail);
        if (email == null) return;
        lockEmail(email);
        assertAvailable(email, ownerUserId);
    }

    private void assertAvailable(String email, UUID ownerUserId) {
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

    private void lockEmail(String email) {
        if (!isPostgres()) return;
        // Transaction-scoped advisory lock: released automatically on commit/rollback.
        entityManager.createNativeQuery("select pg_advisory_xact_lock(hashtextextended(:email, 0))")
                .setParameter("email", email)
                .getSingleResult();
    }

    private boolean isPostgres() {
        Boolean known = postgres;
        if (known != null) return known;
        synchronized (this) {
            if (postgres == null) {
                postgres = detectPostgres();
            }
            return postgres;
        }
    }

    private boolean detectPostgres() {
        try {
            Object dialect = entityManager.getEntityManagerFactory().getProperties().get("hibernate.dialect");
            if (dialect != null && dialect.toString().toLowerCase(Locale.ROOT).contains("postgres")) {
                return true;
            }
        } catch (Exception ignored) {
            // fall through to JDBC metadata
        }
        try {
            final boolean[] result = {false};
            entityManager.unwrap(org.hibernate.Session.class).doWork(conn -> {
                String product = conn.getMetaData().getDatabaseProductName();
                result[0] = product != null && product.toLowerCase(Locale.ROOT).contains("postgres");
            });
            return result[0];
        } catch (Exception e) {
            // Development fallback (e.g. H2): no cross-process advisory lock available.
            return false;
        }
    }

    private static String normalize(String rawEmail) {
        if (rawEmail == null || rawEmail.isBlank()) return null;
        return rawEmail.trim().toLowerCase(Locale.ROOT);
    }
}
