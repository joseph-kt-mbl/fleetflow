package com.fleetflow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.fleetflow.common.Errors;
import com.fleetflow.identity.AppUser;
import com.fleetflow.identity.AppUserRepository;
import com.fleetflow.identity.EmailOwnershipGuard;
import com.fleetflow.identity.OAuthAccount;
import com.fleetflow.identity.OAuthAccountLinkService;
import com.fleetflow.identity.OAuthAccountRepository;
import com.fleetflow.identity.OAuthProvider;

/**
 * A3: the same normalized email may belong to one user (primary and/or OAuth), but never to two users.
 * Concurrent identity writes must serialize on the email.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("local")
@Testcontainers(disabledWithoutDocker = true)
class EmailOwnershipConcurrencyTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17");

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        r.add("spring.datasource.username", POSTGRES::getUsername);
        r.add("spring.datasource.password", POSTGRES::getPassword);
        r.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
    }

    @Autowired private OAuthAccountLinkService linking;
    @Autowired private EmailOwnershipGuard emailGuard;
    @Autowired private AppUserRepository users;
    @Autowired private OAuthAccountRepository oauthAccounts;
    @Autowired private TransactionTemplate tx;

    @Test
    void concurrentRegisterAndLinkCannotClaimSameEmailForDifferentUsers() throws Exception {
        String email = "race-" + UUID.randomUUID() + "@example.com";

        AppUser linkTarget = users.save(new AppUser(
                "link-target-" + UUID.randomUUID() + "@example.com",
                "Link Target",
                "hash",
                false));

        ExecutorService pool = Executors.newFixedThreadPool(2);
        try {
            CountDownLatch ready = new CountDownLatch(2);
            CountDownLatch go = new CountDownLatch(1);

            // Mirrors the registration write path: guard-for-write then create primary-email user.
            Callable<Boolean> register = () -> {
                ready.countDown();
                go.await(5, TimeUnit.SECONDS);
                try {
                    return Boolean.TRUE.equals(tx.execute(status -> {
                        emailGuard.assertEmailAvailableForWrite(email, null);
                        users.saveAndFlush(new AppUser(email, "Race Owner", "hash", false));
                        return true;
                    }));
                } catch (Errors.Conflict e) {
                    return false;
                }
            };

            Callable<Boolean> link = () -> {
                ready.countDown();
                go.await(5, TimeUnit.SECONDS);
                try {
                    linking.linkVerifiedSubject(linkTarget, OAuthProvider.GOOGLE, "sub-" + UUID.randomUUID(), email);
                    return true;
                } catch (Errors.Conflict e) {
                    return false;
                }
            };

            Future<Boolean> f1 = pool.submit(register);
            Future<Boolean> f2 = pool.submit(link);
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            go.countDown();

            boolean registerOk = f1.get(20, TimeUnit.SECONDS);
            boolean linkOk = f2.get(20, TimeUnit.SECONDS);

            long primaryOwners = users.findByEmail(email).map(u -> 1).orElse(0);
            long oauthOwners = oauthAccounts.findByProviderEmail(email).isPresent() ? 1 : 0;

            // Same email may exist in both tables only when owned by the SAME user.
            if (primaryOwners == 1 && oauthOwners == 1) {
                UUID primaryOwner = users.findByEmail(email).orElseThrow().getId();
                UUID oauthOwner = oauthAccounts.findByProviderEmail(email).orElseThrow().getUser().getId();
                assertEquals(primaryOwner, oauthOwner, "same email ended up owned by two different users");
            }

            assertTrue(!(registerOk && linkOk), "both concurrent claims succeeded for the same email");
            assertTrue(primaryOwners + oauthOwners >= 1, "no claim succeeded");

            if (registerOk) {
                UUID primaryOwner = users.findByEmail(email).orElseThrow().getId();
                oauthAccounts.findByProviderEmail(email).ifPresent(a ->
                        assertEquals(primaryOwner, a.getUser().getId(), "email claimed by different users"));
            } else {
                assertTrue(linkOk, "both operations failed");
                assertEquals(linkTarget.getId(), oauthAccounts.findByProviderEmail(email).orElseThrow().getUser().getId());
                assertTrue(users.findByEmail(email).isEmpty(), "primary email was created despite losing the race");
            }
        } finally {
            pool.shutdown();
            pool.awaitTermination(10, TimeUnit.SECONDS);
        }
    }

    @Test
    void sameUserMayOwnEmailAsPrimaryAndOauth() {
        String email = "same-owner-" + UUID.randomUUID() + "@example.com";
        AppUser owner = users.save(new AppUser(email, "Owner", "hash", false));
        linking.linkVerifiedSubject(owner, OAuthProvider.GOOGLE, "sub-" + UUID.randomUUID(), email);

        OAuthAccount linked = oauthAccounts.findByProviderEmail(email).orElseThrow();
        assertEquals(owner.getId(), linked.getUser().getId());
        assertEquals(email, users.findById(owner.getId()).orElseThrow().getEmail());
    }
}
