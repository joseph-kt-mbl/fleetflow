package com.fleetflow;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import com.fleetflow.common.Errors;
import com.fleetflow.common.audit.AuditRepository;
import com.fleetflow.identity.AppUser;
import com.fleetflow.identity.AppUserRepository;
import com.fleetflow.identity.OAuthAccount;
import com.fleetflow.identity.OAuthAccountLinkService;
import com.fleetflow.identity.OAuthAccountRepository;
import com.fleetflow.identity.OAuthLinkIntentRepository;
import com.fleetflow.identity.OAuthProvider;

@SpringBootTest
@ActiveProfiles("local")
@Testcontainers(disabledWithoutDocker = true)
class OAuthAccountLinkServiceTest {

    @Container
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", postgres::getJdbcUrl);
        r.add("spring.datasource.username", postgres::getUsername);
        r.add("spring.datasource.password", postgres::getPassword);
        r.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
    }

    @Autowired OAuthAccountLinkService linking;
    @Autowired OAuthAccountRepository accounts;
    @Autowired OAuthLinkIntentRepository intents;
    @Autowired AppUserRepository users;
    @Autowired AuditRepository audit;

    @BeforeEach
    void clean() {
        intents.deleteAll();
        accounts.deleteAll();
        audit.deleteAll();
        users.deleteAll();
    }

    @Test
    void linksGoogleAccountWithoutChangingPrimaryEmail() {
        AppUser user = users.save(new AppUser("owner@example.com", "Owner", "hashed", false));

        String token = linking.startLink(user.getId(), OAuthProvider.GOOGLE);
        linking.consumeLinkToken(token, OAuthProvider.GOOGLE, "google-sub-1", "different@gmail.com");

        AppUser reloaded = users.findById(user.getId()).orElseThrow();
        OAuthAccount account = accounts.findByUser_IdAndProvider(user.getId(), OAuthProvider.GOOGLE).orElseThrow();
        assertEquals("owner@example.com", reloaded.getEmail());
        assertEquals("google-sub-1", account.getProviderSubject());
        assertEquals("different@gmail.com", account.getProviderEmail());
    }

    @Test
    void relinkingSameSubjectIsIdempotent() {
        AppUser user = users.save(new AppUser("a@example.com", "A", "hashed", false));
        linking.consumeLinkToken(linking.startLink(user.getId(), OAuthProvider.GOOGLE), OAuthProvider.GOOGLE, "sub-x", "a@gmail.com");
        linking.consumeLinkToken(linking.startLink(user.getId(), OAuthProvider.GOOGLE), OAuthProvider.GOOGLE, "sub-x", "a@gmail.com");

        assertEquals(1, accounts.findByUser_IdOrderByCreatedAtAsc(user.getId()).size());
    }

    @Test
    void rejectsSubjectLinkedToAnotherUser() {
        AppUser a = users.save(new AppUser("a@example.com", "A", "hashed", false));
        AppUser b = users.save(new AppUser("b@example.com", "B", "hashed", false));
        linking.consumeLinkToken(linking.startLink(a.getId(), OAuthProvider.GOOGLE), OAuthProvider.GOOGLE, "sub-shared", "a@gmail.com");

        Errors.Conflict ex = assertThrows(Errors.Conflict.class,
                () -> linking.consumeLinkToken(linking.startLink(b.getId(), OAuthProvider.GOOGLE), OAuthProvider.GOOGLE, "sub-shared", "b@gmail.com"));
        assertTrue(ex.getMessage().toLowerCase().contains("linked"));
        assertTrue(accounts.findByUser_IdAndProvider(b.getId(), OAuthProvider.GOOGLE).isEmpty());
    }

    @Test
    void rejectsDifferentGoogleAccountWhenOneAlreadyLinked() {
        AppUser user = users.save(new AppUser("a@example.com", "A", "hashed", false));
        linking.consumeLinkToken(linking.startLink(user.getId(), OAuthProvider.GOOGLE), OAuthProvider.GOOGLE, "sub-1", "a@gmail.com");

        assertThrows(Errors.Conflict.class,
                () -> linking.consumeLinkToken(linking.startLink(user.getId(), OAuthProvider.GOOGLE), OAuthProvider.GOOGLE, "sub-2", "other@gmail.com"));
    }

    @Test
    void expiredOrReusedTokenIsRejected() {
        AppUser user = users.save(new AppUser("a@example.com", "A", "hashed", false));
        String token = linking.startLink(user.getId(), OAuthProvider.GOOGLE);
        linking.consumeLinkToken(token, OAuthProvider.GOOGLE, "sub-1", "a@gmail.com");

        assertThrows(Errors.Unauthorized.class,
                () -> linking.consumeLinkToken(token, OAuthProvider.GOOGLE, "sub-1", "a@gmail.com"));
    }

    @Test
    void startingANewLinkInvalidatesThePreviousToken() {
        AppUser user = users.save(new AppUser("a@example.com", "A", "hashed", false));
        String firstToken = linking.startLink(user.getId(), OAuthProvider.GOOGLE);
        String secondToken = linking.startLink(user.getId(), OAuthProvider.GOOGLE);

        assertThrows(Errors.Unauthorized.class,
                () -> linking.consumeLinkToken(firstToken, OAuthProvider.GOOGLE, "sub-1", "a@gmail.com"));
        linking.consumeLinkToken(secondToken, OAuthProvider.GOOGLE, "sub-1", "a@gmail.com");
        assertEquals(1, accounts.findByUser_IdAndProvider(user.getId(), OAuthProvider.GOOGLE).stream().count());
    }

    @Test
    void rejectsGoogleEmailUsedAsAnotherUsersPrimaryEmail() {
        AppUser victim = users.save(new AppUser("victim@gmail.com", "Victim", "hash", false));
        AppUser driver = users.save(new AppUser("driver@example.com", "Driver", "hash", false));

        assertThrows(Errors.OAuthEmailConflict.class,
                () -> linking.consumeLinkToken(linking.startLink(driver.getId(), OAuthProvider.GOOGLE),
                        OAuthProvider.GOOGLE, "sub-gmail", victim.getEmail()));

        assertTrue(accounts.findByUser_IdAndProvider(driver.getId(), OAuthProvider.GOOGLE).isEmpty());
        assertEquals("victim@gmail.com", users.findById(victim.getId()).orElseThrow().getEmail());
    }

    @Test
    void rejectsGoogleEmailAlreadyLinkedToAnotherUser() {
        AppUser first = users.save(new AppUser("first@example.com", "First", "hash", false));
        AppUser second = users.save(new AppUser("second@example.com", "Second", "hash", false));
        linking.consumeLinkToken(linking.startLink(first.getId(), OAuthProvider.GOOGLE),
                OAuthProvider.GOOGLE, "sub-first", "shared@gmail.com");

        assertThrows(Errors.OAuthEmailConflict.class,
                () -> linking.consumeLinkToken(linking.startLink(second.getId(), OAuthProvider.GOOGLE),
                        OAuthProvider.GOOGLE, "sub-second", "SHARED@GMAIL.COM"));

        assertTrue(accounts.findByUser_IdAndProvider(second.getId(), OAuthProvider.GOOGLE).isEmpty());
    }

    @Test
    void allowsGoogleEmailEqualToTheLinkingUsersPrimaryEmail() {
        AppUser user = users.save(new AppUser("owner@gmail.com", "Owner", "hash", false));

        linking.consumeLinkToken(linking.startLink(user.getId(), OAuthProvider.GOOGLE),
                OAuthProvider.GOOGLE, "sub-owner", "OWNER@GMAIL.COM");

        assertEquals(1, accounts.findByUser_IdAndProvider(user.getId(), OAuthProvider.GOOGLE).stream().count());
        assertEquals("owner@gmail.com", users.findById(user.getId()).orElseThrow().getEmail());
    }
}
