package com.fleetflow;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.UUID;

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
import com.fleetflow.identity.AppUser;
import com.fleetflow.identity.AppUserRepository;
import com.fleetflow.identity.AuthService;
import com.fleetflow.identity.EmailOwnershipGuard;
import com.fleetflow.identity.IdentityDtos.GoogleRegisterCompanyRequest;
import com.fleetflow.identity.IdentityDtos.RegisterCompanyRequest;
import com.fleetflow.identity.OAuthAccountLinkService;
import com.fleetflow.identity.OAuthProvider;

@SpringBootTest
@ActiveProfiles("local")
@Testcontainers(disabledWithoutDocker = true)
class OAuthEmailOwnershipTest {

    @Container
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17");

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", postgres::getJdbcUrl);
        r.add("spring.datasource.username", postgres::getUsername);
        r.add("spring.datasource.password", postgres::getPassword);
        r.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
    }

    @Autowired AuthService auth;
    @Autowired OAuthAccountLinkService linking;
    @Autowired EmailOwnershipGuard guard;
    @Autowired AppUserRepository users;

    @Test
    void registerCompanyRejectsPrimaryEmailAlreadyLinkedToAnotherUser() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        AppUser linked = users.save(new AppUser("owner-" + suffix + "@example.com", "Owner", "hash", false));
        String takenEmail = "taken-" + suffix + "@gmail.com";
        linking.consumeLinkToken(linking.startLink(linked.getId(), OAuthProvider.GOOGLE),
                OAuthProvider.GOOGLE, "sub-" + suffix, takenEmail);

        assertThrows(Errors.OAuthEmailConflict.class, () -> auth.registerCompany(new RegisterCompanyRequest(
                "Other Co", "ops@example.com", null, "Other", takenEmail, "a-long-password-1")));

        assertTrue(users.findByEmail(takenEmail).isEmpty());
    }

    @Test
    void googleRegistrationRejectsEmailAlreadyLinkedToAnotherUser() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        AppUser linked = users.save(new AppUser("owner-" + suffix + "@example.com", "Owner", "hash", false));
        String takenEmail = "taken2-" + suffix + "@gmail.com";
        linking.consumeLinkToken(linking.startLink(linked.getId(), OAuthProvider.GOOGLE),
                OAuthProvider.GOOGLE, "sub-" + suffix, takenEmail);

        assertThrows(Errors.OAuthEmailConflict.class, () -> auth.registerCompanyWithGoogle(
                new GoogleRegisterCompanyRequest("Other Co", "ops@example.com", null, "Other"),
                "new-sub-" + suffix, takenEmail));

        assertTrue(users.findByEmail(takenEmail).isEmpty());
    }

    @Test
    void guardNormalizesCaseAndAllowsTheOwner() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        AppUser user = users.save(new AppUser("case-" + suffix + "@example.com", "Owner", "hash", false));

        assertThrows(Errors.OAuthEmailConflict.class,
                () -> guard.assertEmailAvailable("CASE-" + suffix + "@EXAMPLE.COM", null));
        assertDoesNotThrow(() -> guard.assertEmailAvailable(user.getEmail(), user.getId()));
    }
}
