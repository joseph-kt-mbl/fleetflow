package com.fleetflow.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;

public class GoogleOAuthAuthorizationRequestResolver
        implements OAuth2AuthorizationRequestResolver {

    private final DefaultOAuth2AuthorizationRequestResolver delegate;

    public GoogleOAuthAuthorizationRequestResolver(
            ClientRegistrationRepository registrations) {
        this.delegate = new DefaultOAuth2AuthorizationRequestResolver(
                registrations, "/oauth2/authorization");
    }

    @Override
    public OAuth2AuthorizationRequest resolve(HttpServletRequest request) {
        return captureIntent(request, delegate.resolve(request));
    }

    @Override
    public OAuth2AuthorizationRequest resolve(
            HttpServletRequest request, String clientRegistrationId) {
        return captureIntent(
                request, delegate.resolve(request, clientRegistrationId));
    }

    private OAuth2AuthorizationRequest captureIntent(
            HttpServletRequest request,
            OAuth2AuthorizationRequest authorizationRequest) {

        if (authorizationRequest != null
                && request.getRequestURI().endsWith("/google")) {
            String intentParam = request.getParameter("intent");
            String intent = "register".equals(intentParam) ? "register"
                    : "link".equals(intentParam) ? "link" : "login";

            var session = request.getSession(true);
            session.setAttribute("oauth_intent", intent);
            if ("link".equals(intent)) {
                String linkToken = request.getParameter("link_token");
                if (linkToken != null && !linkToken.isBlank()) {
                    session.setAttribute("oauth_link_token", linkToken);
                }
            } else {
                session.removeAttribute("oauth_link_token");
            }
        }

        return authorizationRequest;
    }
}
