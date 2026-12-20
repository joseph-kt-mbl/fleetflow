package com.fleetflow.security;

import java.io.IOException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

@Component
public class OAuthLoginFailureHandler implements AuthenticationFailureHandler {
    private static final Logger log = LoggerFactory.getLogger(OAuthLoginFailureHandler.class);

    @Value("${app.frontend-url:http://localhost:3000}")
    private String frontendUrl;
	
	@Value("${fleetflow.oauth.link-cookie-secure:false}")
    private boolean linkCookieSecure;


    @Override
    public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response,
                                        AuthenticationException exception) throws IOException {
        OAuthLinkCookie.consume(request, response, linkCookieSecure);
		
		HttpSession session = request.getSession(false);
        boolean linking = session != null && "link".equals(session.getAttribute("oauth_intent"));
        if (session != null) {
            session.removeAttribute("oauth_intent");
            session.removeAttribute("oauth_link_token");
        }
        String path = linking ? "/app/settings" : "/login";
        String reason = linking ? "link_cancelled" : "failed";
        log.info("OAuth login failed (linking={}): {}", linking, exception.getClass().getSimpleName());
        String url = UriComponentsBuilder.fromUriString(frontendUrl)
                .path(path)
                .queryParam("oauth", reason)
                .build()
                .toUriString();
        response.sendRedirect(url);
    }
}
