package com.fleetflow.security;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.test.util.ReflectionTestUtils;

import com.fleetflow.common.Errors;
import com.fleetflow.identity.AppUser;
import com.fleetflow.identity.EmailOwnershipGuard;
import com.fleetflow.identity.OAuthAccount;
import com.fleetflow.identity.OAuthAccountLinkService;
import com.fleetflow.identity.OAuthAccountRepository;
import com.fleetflow.identity.OAuthLoginGrantService;
import com.fleetflow.identity.OAuthProvider;

import jakarta.servlet.http.Cookie;

class OAuthLoginSuccessHandlerTest {

    private OAuthAccountRepository accounts;
    private OAuthLoginGrantService grants;
    private OAuthAccountLinkService linking;
    private EmailOwnershipGuard emailGuard;
    private OAuthLoginSuccessHandler handler;

    @BeforeEach
    void setUp() {
        accounts = mock(OAuthAccountRepository.class);
        grants = mock(OAuthLoginGrantService.class);
        linking = mock(OAuthAccountLinkService.class);
        emailGuard = mock(EmailOwnershipGuard.class);
        handler = new OAuthLoginSuccessHandler(accounts, grants, linking, emailGuard);
        ReflectionTestUtils.setField(handler, "frontendUrl", "http://localhost:3000");
    }

    @Test
    void linkIntentLinksAccountWithoutCreatingLoginGrant() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        var session = request.getSession();
        session.setAttribute("oauth_intent", "link");
        session.setAttribute("oauth_link_token", "raw-link-token");
        request.setCookies(new Cookie("ff_oauth_link", "raw-link-token"));

        handler.onAuthenticationSuccess(request, response, authentication(oidcUser(true)));

        assertEquals("http://localhost:3000/app/settings?oauth=linked", response.getRedirectedUrl());
        verify(linking).consumeLinkToken("raw-link-token", OAuthProvider.GOOGLE, "google-sub", "google@gmail.com");
        verifyNoInteractions(grants);
        assertNull(session.getAttribute("oauth_intent"));
        assertNull(session.getAttribute("oauth_link_token"));
    }

    @Test
    void unverifiedLinkRedirectsToSettingsWithReason() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        var session = request.getSession();
        session.setAttribute("oauth_intent", "link");
        session.setAttribute("oauth_link_token", "raw-link-token");
        request.setCookies(new Cookie("ff_oauth_link", "raw-link-token"));

        handler.onAuthenticationSuccess(request, response, authentication(oidcUser(false)));

        assertEquals("http://localhost:3000/app/settings?oauth=link_unverified", response.getRedirectedUrl());
        verifyNoInteractions(linking, grants);
        assertNull(session.getAttribute("oauth_intent"));
    }

    @Test
    void conflictMapsToSettingsConflictReason() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        var session = request.getSession();
        session.setAttribute("oauth_intent", "link");
        session.setAttribute("oauth_link_token", "raw-link-token");
        request.setCookies(new Cookie("ff_oauth_link", "raw-link-token"));
        doThrow(new Errors.Conflict("already linked"))
                .when(linking)
                .consumeLinkToken("raw-link-token", OAuthProvider.GOOGLE, "google-sub", "google@gmail.com");

        handler.onAuthenticationSuccess(request, response, authentication(oidcUser(true)));

        assertEquals("http://localhost:3000/app/settings?oauth=link_conflict", response.getRedirectedUrl());
        verifyNoInteractions(grants);
    }

    @Test
    void expiredLinkTokenMapsToSettingsExpiredReason() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        var session = request.getSession();
        session.setAttribute("oauth_intent", "link");
        session.setAttribute("oauth_link_token", "raw-link-token");
        request.setCookies(new Cookie("ff_oauth_link", "raw-link-token"));
        doThrow(new Errors.Unauthorized("expired"))
                .when(linking)
                .consumeLinkToken("raw-link-token", OAuthProvider.GOOGLE, "google-sub", "google@gmail.com");

        handler.onAuthenticationSuccess(request, response, authentication(oidcUser(true)));

        assertEquals("http://localhost:3000/app/settings?oauth=link_expired", response.getRedirectedUrl());
        verifyNoInteractions(grants);
    }

    @Test
    void emailConflictMapsToSettingsEmailConflictReason() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        var session = request.getSession();
        session.setAttribute("oauth_intent", "link");
        session.setAttribute("oauth_link_token", "raw-link-token");
        request.setCookies(new Cookie("ff_oauth_link", "raw-link-token"));

        doThrow(new Errors.OAuthEmailConflict("email already owned"))
                .when(linking)
                .consumeLinkToken("raw-link-token", OAuthProvider.GOOGLE, "google-sub", "google@gmail.com");

        handler.onAuthenticationSuccess(request, response, authentication(oidcUser(true)));

        assertEquals("http://localhost:3000/app/settings?oauth=link_email_conflict", response.getRedirectedUrl());
        verifyNoInteractions(grants);
    }

    @Test
    void loginIntentStillCreatesAnOAuthGrant() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        AppUser user = new AppUser("owner@example.com", "Owner", "hash", false);
        when(accounts.findByProviderAndProviderSubject(OAuthProvider.GOOGLE, "google-sub"))
                .thenReturn(Optional.of(new OAuthAccount(user, OAuthProvider.GOOGLE, "google-sub")));
        when(grants.create(user)).thenReturn("login-code");

        handler.onAuthenticationSuccess(request, response, authentication(oidcUser(true)));

        assertEquals("http://localhost:3000/oauth/callback?code=login-code", response.getRedirectedUrl());
        verify(grants).create(user);
        verify(linking, never()).consumeLinkToken(any(), any(), any(), any());
    }

    @Test
    void legacyEmailConflictBlocksGoogleLogin() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        AppUser user = new AppUser("driver@example.com", "Driver", "hash", false);
        when(accounts.findByProviderAndProviderSubject(OAuthProvider.GOOGLE, "google-sub"))
                .thenReturn(Optional.of(new OAuthAccount(user, OAuthProvider.GOOGLE, "google-sub", "google@gmail.com")));
        doThrow(new Errors.OAuthEmailConflict("email already owned"))
                .when(emailGuard)
                .assertEmailAvailable("google@gmail.com", user.getId());

        handler.onAuthenticationSuccess(request, response, authentication(oidcUser(true)));

        assertEquals("http://localhost:3000/login?oauth=email_conflict", response.getRedirectedUrl());
        verifyNoInteractions(grants);
    }

    private static Authentication authentication(OidcUser user) {
        Authentication authentication = mock(Authentication.class);
        when(authentication.getPrincipal()).thenReturn(user);
        return authentication;
    }

    private static OidcUser oidcUser(boolean verified) {
        OidcUser user = mock(OidcUser.class);
        doReturn(verified).when(user).getClaim("email_verified");
        when(user.getSubject()).thenReturn("google-sub");
        when(user.getEmail()).thenReturn("google@gmail.com");
        return user;
    }
}
