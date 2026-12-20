package com.fleetflow.identity;

import java.util.List;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
//
import org.springframework.web.util.UriComponentsBuilder;

import com.fleetflow.identity.IdentityDtos.LinkStartResponse;
import com.fleetflow.identity.IdentityDtos.LinkedOAuthAccount;
import com.fleetflow.security.CurrentUser;
import com.fleetflow.security.OAuthLinkCookie;
import jakarta.servlet.http.HttpServletResponse;

@RestController
@RequestMapping("/api/v1/me/oauth-accounts")
public class OAuthAccountController {
    private static final String GOOGLE_LINK_URL = "/oauth2/authorization/google?intent=link";

    private final OAuthAccountRepository accounts;
    private final OAuthAccountLinkService linking;
	
    @Value("${fleetflow.oauth.link-cookie-secure:false}")
    private boolean linkCookieSecure;

    public OAuthAccountController(OAuthAccountRepository accounts, OAuthAccountLinkService linking) {
        this.accounts = accounts;
        this.linking = linking;
    }

    @GetMapping
    public List<LinkedOAuthAccount> list() {
        UUID userId = CurrentUser.get().userId();
        return accounts.findByUser_IdOrderByCreatedAtAsc(userId).stream()
                .map(a -> new LinkedOAuthAccount(a.getProvider(), a.getProviderEmail(), a.getCreatedAt()))
                .toList();
    }

    @PostMapping("/google/link")
    @ResponseStatus(HttpStatus.CREATED)
    public LinkStartResponse startGoogleLink(HttpServletResponse response) {
        String token = linking.startLink(CurrentUser.get().userId(), OAuthProvider.GOOGLE);
         OAuthLinkCookie.issue(response, token, linkCookieSecure);
        return new LinkStartResponse(GOOGLE_LINK_URL);
    }
}