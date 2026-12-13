package com.fleetflow.security;

import com.fleetflow.identity.OAuthAccount;
import com.fleetflow.identity.OAuthAccountRepository;
import com.fleetflow.identity.OAuthLoginGrantService;
import com.fleetflow.identity.OAuthProvider;
import com.fleetflow.identity.UserStatus;
import java.io.IOException;
import org.slf4j.LoggerFactory;
import org.slf4j.Logger;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class OAuthLoginSuccessHandler implements AuthenticationSuccessHandler {

    private final OAuthAccountRepository oauthAccounts;
    private final OAuthLoginGrantService grants;
    private static final Logger log =
            LoggerFactory.getLogger(OAuthLoginSuccessHandler.class);

    @Value("${app.frontend-url:http://localhost:3000}")
    private String frontendUrl;

    public OAuthLoginSuccessHandler(
            OAuthAccountRepository oauthAccounts,
            OAuthLoginGrantService grants
    ) {
        this.oauthAccounts = oauthAccounts;
        this.grants = grants;
    }

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication
    ) throws IOException, ServletException {

        if (!(authentication.getPrincipal() instanceof OidcUser oidcUser)
                || !Boolean.TRUE.equals(oidcUser.getClaim("email_verified"))) {
            redirectToLogin(response, "failed");
            return;
        }

        String subject = oidcUser.getSubject();
        log.info("Google OAuth success. Subject: {}", subject);

        var session = request.getSession(false);

        String intent = session != null
                && "register".equals(session.getAttribute("oauth_intent"))
                ? "register"
                : "login";

        if ("register".equals(intent)) {
            session.setAttribute("google_registration_subject", subject);
            session.setAttribute("google_registration_email", oidcUser.getEmail());
            session.setAttribute("google_registration_name", oidcUser.getFullName());

            session.removeAttribute("oauth_intent");

            response.sendRedirect(frontendUrl + "/oauth/register-company");
            return;
        }

        OAuthAccount account = oauthAccounts
                .findByProviderAndProviderSubject(OAuthProvider.GOOGLE, subject)
                .orElse(null);
        log.info("Google account linked: {}", account != null);
        if (account == null) {
            redirectToLogin(response, "unlinked");
            return;
        }
        if (account.getUser().getStatus() != UserStatus.ACTIVE) {
            redirectToLogin(response, "inactive");
            return;
        }

        String code = grants.create(account.getUser());
        log.info("OAuth login grant created successfully");

        String redirectUrl = UriComponentsBuilder
                .fromUriString(frontendUrl)
                .path("/oauth/callback")
                .queryParam("code", code)
                .build()
                .toUriString();

        response.sendRedirect(redirectUrl);
    }

    /** Sends the browser back to the app's sign-in page with a reason instead of a Whitelabel 401. */
    private void redirectToLogin(HttpServletResponse response, String reason) throws IOException {
        String url = UriComponentsBuilder
                .fromUriString(frontendUrl)
                .path("/login")
                .queryParam("oauth", reason)
                .build()
                .toUriString();
        response.sendRedirect(url);
    }
}