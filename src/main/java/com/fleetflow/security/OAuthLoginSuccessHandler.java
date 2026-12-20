package com.fleetflow.security;

import com.fleetflow.common.Errors;
import com.fleetflow.identity.EmailOwnershipGuard;
import com.fleetflow.identity.OAuthAccount;
import com.fleetflow.identity.OAuthAccountLinkService;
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
import jakarta.servlet.http.HttpSession;

@Component
public class OAuthLoginSuccessHandler implements AuthenticationSuccessHandler {

    private final OAuthAccountRepository oauthAccounts;
    private final OAuthLoginGrantService grants;
    private final OAuthAccountLinkService linking;
    private final EmailOwnershipGuard emailGuard;
    private static final Logger log =
            LoggerFactory.getLogger(OAuthLoginSuccessHandler.class);

    @Value("${app.frontend-url:http://localhost:3000}")
    private String frontendUrl;
	
	@Value("${fleetflow.oauth.link-cookie-secure:false}")
    private boolean linkCookieSecure;

    public OAuthLoginSuccessHandler(
            OAuthAccountRepository oauthAccounts,
            OAuthLoginGrantService grants,
            OAuthAccountLinkService linking,
            EmailOwnershipGuard emailGuard
    ) {
        this.oauthAccounts = oauthAccounts;
        this.grants = grants;
        this.linking = linking;
        this.emailGuard = emailGuard;
    }

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication
    ) throws IOException, ServletException {

        HttpSession session = request.getSession(false);
        String intent = resolveIntent(session);
        String cookieToken = OAuthLinkCookie.consume(request, response, linkCookieSecure);
        
		if (!(authentication.getPrincipal() instanceof OidcUser oidcUser)) {
            redirectToLogin(request, response, "failed");
            return;
        }
        if (!Boolean.TRUE.equals(oidcUser.getClaim("email_verified"))) {
            if ("link".equals(intent)) {
                clearOAuthSession(session);
                redirectToSettings(response, "link_unverified");
            } else {
                redirectToLogin(request, response, "failed");
            }
            return;
        }

        String subject = oidcUser.getSubject();
        String email = oidcUser.getEmail();
        log.info("Google OAuth success. Subject: {}", subject);

		        if ("link".equals(intent)) {
            String sessionToken = session == null ? null : (String) session.getAttribute("oauth_link_token");
            clearOAuthSession(session);
            if (!OAuthLinkCookie.matches(sessionToken, cookieToken)) {
                log.warn("Rejected Google link: link cookie missing or not matching the session");
                redirectToSettings(response, "link_expired");
                return;
            }
            try {
                linking.consumeLinkToken(sessionToken, OAuthProvider.GOOGLE, subject, email);
                redirectToSettings(response, "linked");
            } catch (Errors.Unauthorized e) {
                redirectToSettings(response, "link_expired");
            } catch (Errors.OAuthEmailConflict e) {
                redirectToSettings(response, "link_email_conflict");
            } catch (Errors.Conflict e) {
                redirectToSettings(response, "link_conflict");
            } catch (RuntimeException e) {
                log.warn("Google account linking failed", e);
                redirectToSettings(response, "link_failed");
            }
            return;
        }

        if ("register".equals(intent)) {
            session.setAttribute("google_registration_subject", subject);
            session.setAttribute("google_registration_email", email);
            session.setAttribute("google_registration_name", oidcUser.getFullName());
            session.removeAttribute("oauth_intent");
            session.removeAttribute("oauth_link_token");

            response.sendRedirect(frontendUrl + "/oauth/register-company");
            return;
        }

        OAuthAccount account = oauthAccounts
                .findByProviderAndProviderSubject(OAuthProvider.GOOGLE, subject)
                .orElse(null);
        log.info("Google account linked: {}", account != null);
        if (account == null) {
            redirectToLogin(request, response, "unlinked");
            return;
        }
        if (account.getUser().getStatus() != UserStatus.ACTIVE) {
            redirectToLogin(request, response, "inactive");
            return;
        }
        try {
            emailGuard.assertEmailAvailable(account.getProviderEmail(), account.getUser().getId());
        } catch (Errors.OAuthEmailConflict e) {
            log.warn("Blocked Google login: linked email belongs to a different FleetFlow account", e);
            redirectToLogin(request, response, "email_conflict");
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
    private void redirectToLogin(HttpServletRequest request, HttpServletResponse response, String reason) throws IOException {
        HttpSession session = request.getSession(false);
        if (session != null && "link".equals(session.getAttribute("oauth_intent"))) {
            clearOAuthSession(session);
            redirectToSettings(response, "link_failed");
            return;
        }
        clearOAuthSession(session);
        String url = UriComponentsBuilder
                .fromUriString(frontendUrl)
                .path("/login")
                .queryParam("oauth", reason)
                .build()
                .toUriString();
        response.sendRedirect(url);
    }

    private void redirectToSettings(HttpServletResponse response, String reason) throws IOException {
        String url = UriComponentsBuilder
                .fromUriString(frontendUrl)
                .path("/app/settings")
                .queryParam("oauth", reason)
                .build()
                .toUriString();
        response.sendRedirect(url);
    }

    private static String resolveIntent(HttpSession session) {
        if (session == null) return "login";
        Object value = session.getAttribute("oauth_intent");
        return "register".equals(value) || "link".equals(value) ? (String) value : "login";
    }

    private static void clearOAuthSession(HttpSession session) {
        if (session == null) return;
        session.removeAttribute("oauth_intent");
        session.removeAttribute("oauth_link_token");
    }
}
