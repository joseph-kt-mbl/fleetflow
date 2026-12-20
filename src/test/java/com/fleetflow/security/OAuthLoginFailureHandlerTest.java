package com.fleetflow.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.util.ReflectionTestUtils;

import jakarta.servlet.http.Cookie;

class OAuthLoginFailureHandlerTest {

    private OAuthLoginFailureHandler handler;

    @BeforeEach
    void setUp() {
        handler = new OAuthLoginFailureHandler();
        ReflectionTestUtils.setField(handler, "frontendUrl", "http://localhost:3000");
    }

    @Test
    void linkFailureRedirectsToSettingsAndClearsIntent() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        var session = request.getSession();
        session.setAttribute("oauth_intent", "link");
        session.setAttribute("oauth_link_token", "raw-link-token");
        request.setCookies(new Cookie("ff_oauth_link", "raw-link-token"));

        handler.onAuthenticationFailure(request, response, new BadCredentialsException("denied"));

        assertEquals("http://localhost:3000/app/settings?oauth=link_cancelled", response.getRedirectedUrl());
        assertNull(session.getAttribute("oauth_intent"));
        assertNull(session.getAttribute("oauth_link_token"));
    }

    @Test
    void loginFailureRedirectsToLogin() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.onAuthenticationFailure(request, response, new BadCredentialsException("denied"));

        assertEquals("http://localhost:3000/login?oauth=failed", response.getRedirectedUrl());
    }
}
