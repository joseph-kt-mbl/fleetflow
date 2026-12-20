package com.fleetflow;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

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
import com.fleetflow.identity.IdentityDtos.LoginResponse;
import com.fleetflow.identity.Membership;
import com.fleetflow.identity.MembershipRepository;
import com.fleetflow.identity.OAuthLoginGrantService;
import com.fleetflow.identity.Tenant;
import com.fleetflow.identity.TenantRepository;
import com.fleetflow.security.Role;

@SpringBootTest
@ActiveProfiles("local")
@Testcontainers(disabledWithoutDocker = true)
class OAuthExchangeTest {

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
    @Autowired OAuthLoginGrantService grants;
    @Autowired AppUserRepository users;
    @Autowired TenantRepository tenants;
    @Autowired MembershipRepository memberships;

    @Test
    void multipleWorkspacesDeferTenantSelectionLikePasswordLogin() {
        String email = "oauth-multi-" + UUID.randomUUID() + "@example.com";
        AppUser user = users.save(new AppUser(email, "OAuth Owner", null, false));
        Tenant first = tenants.save(new Tenant("First OAuth Co", "first@example.com", null));
        Tenant second = tenants.save(new Tenant("Second OAuth Co", "second@example.com", null));
        memberships.save(new Membership(first.getId(), user.getId(), Role.COMPANY_OWNER));
        memberships.save(new Membership(second.getId(), user.getId(), Role.DISPATCHER));

        String code = grants.create(user);
        LoginResponse response = auth.exchangeOAuthCode(code);

        assertNotNull(response.accessToken());
        assertNull(response.tenantId(), "multiple active workspaces require explicit selection");
        assertNull(response.role());
        assertEquals(2, response.workspaces().size());
        assertThrows(Errors.Unauthorized.class, () -> auth.exchangeOAuthCode(code), "grant is single use");
    }
}
