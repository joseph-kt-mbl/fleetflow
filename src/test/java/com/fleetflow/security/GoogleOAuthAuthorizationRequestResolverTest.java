package com.fleetflow.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;

import jakarta.servlet.http.Cookie;

class GoogleOAuthAuthorizationRequestResolverTest {

    private GoogleOAuthAuthorizationRequestResolver resolver;

    @BeforeEach
    void setUp() {
        ClientRegistration google = ClientRegistration.withRegistrationId("google")
                .clientId("id").clientSecret("secret")
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri("{baseUrl}/login/oauth2/code/{registrationId}")
                .scope("openid", "email")
                .authorizationUri("https://accounts.google.com/o/oauth2/v2/auth")
                .tokenUri("https://oauth2.googleapis.com/token")
                .build();
        resolver = new GoogleOAuthAuthorizationRequestResolver(new InMemoryClientRegistrationRepository(google));
    }

    private static MockHttpServletRequest linkRequest() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/oauth2/authorization/google");
        request.setServletPath("/oauth2/authorization/google");
        request.setParameter("intent", "link");
        return request;
    }

    @Test
    void linkTokenIsTakenFromCookie() {
        MockHttpServletRequest request = linkRequest();
        request.setCookies(new Cookie("ff_oauth_link", "cookie-token"));

        resolver.resolve(request);

        assertEquals("cookie-token", request.getSession(false).getAttribute("oauth_link_token"));
    }

    @Test
    void craftedLinkTokenQueryParameterIsIgnored() {
        MockHttpServletRequest request = linkRequest();
        request.setParameter("link_token", "attacker-token");

        resolver.resolve(request);

        assertNull(request.getSession(false).getAttribute("oauth_link_token"));
    }

    @Test
    void missingCookieDropsStaleSessionToken() {
        MockHttpServletRequest request = linkRequest();
        request.getSession().setAttribute("oauth_link_token", "stale-token");

        resolver.resolve(request);

        assertNull(request.getSession(false).getAttribute("oauth_link_token"));
    }

    @Test
    void cookieIsNotUsedForNonLinkIntents() {
        MockHttpServletRequest request = linkRequest();
        request.setParameter("intent", "login");
        request.setCookies(new Cookie("ff_oauth_link", "cookie-token"));

        resolver.resolve(request);

        assertNull(request.getSession(false).getAttribute("oauth_link_token"));
    }
}