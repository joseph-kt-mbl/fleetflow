package com.fleetflow.identity;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.util.ReflectionTestUtils;

import com.fleetflow.identity.IdentityDtos.LinkStartResponse;
import com.fleetflow.identity.IdentityDtos.LinkedOAuthAccount;

class OAuthAccountControllerTest {

    private static final UUID USER_ID = UUID.randomUUID();
    private static final UUID TENANT_ID = UUID.randomUUID();

    private OAuthAccountRepository accounts;
    private OAuthAccountLinkService linking;
    private OAuthAccountController controller;

    @BeforeEach
    void setUp() {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "none")
                .subject(USER_ID.toString())
                .claim("tenant", TENANT_ID.toString())
                .build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));

        accounts = mock(OAuthAccountRepository.class);
        linking = mock(OAuthAccountLinkService.class);
        controller = new OAuthAccountController(accounts, linking);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void listsLinkedAccountsForCurrentUserOnly() {
        Instant linkedAt = Instant.parse("2026-12-20T12:00:00Z");
        AppUser user = new AppUser("owner@example.com", "Owner", "hash", false);
        when(accounts.findByUser_IdOrderByCreatedAtAsc(USER_ID))
                .thenReturn(List.of(new OAuthAccount(user, OAuthProvider.GOOGLE, "google-sub", "google@gmail.com")));

        List<LinkedOAuthAccount> result = controller.list();

        verify(accounts).findByUser_IdOrderByCreatedAtAsc(USER_ID);
        assertEquals(1, result.size());
        assertEquals(OAuthProvider.GOOGLE, result.get(0).provider());
        assertEquals("google@gmail.com", result.get(0).providerEmail());
        assertEquals(linkedAt.isBefore(Instant.now()), result.get(0).linkedAt().isBefore(Instant.now()));
    }

        @Test
    void startsGoogleLinkWithTokenInCookieOnly() {
        when(linking.startLink(USER_ID, OAuthProvider.GOOGLE)).thenReturn("raw-link-token");
        MockHttpServletResponse http = new MockHttpServletResponse();

        LinkStartResponse response = controller.startGoogleLink(http);

        verify(linking).startLink(USER_ID, OAuthProvider.GOOGLE);
        assertEquals("/oauth2/authorization/google?intent=link", response.authorizationUrl());
        assertFalse(response.authorizationUrl().contains("raw-link-token"));
        String cookie = http.getHeader("Set-Cookie");
        assertTrue(cookie.contains("ff_oauth_link=raw-link-token"));
        assertTrue(cookie.contains("HttpOnly"));
        assertTrue(cookie.contains("SameSite=Lax"));
        assertTrue(cookie.contains("Path=/"));
        assertTrue(cookie.contains("Max-Age=300"));
        assertFalse(cookie.contains("Secure"));
    }

    @Test
    void cookieIsSecureWhenConfigured() {
        when(linking.startLink(USER_ID, OAuthProvider.GOOGLE)).thenReturn("raw-link-token");
        ReflectionTestUtils.setField(controller, "linkCookieSecure", true);
        MockHttpServletResponse http = new MockHttpServletResponse();

        controller.startGoogleLink(http);

        assertTrue(http.getHeader("Set-Cookie").contains("Secure"));
    }
}
