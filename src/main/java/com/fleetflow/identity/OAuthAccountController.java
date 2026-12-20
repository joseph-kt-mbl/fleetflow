package com.fleetflow.identity;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

import com.fleetflow.identity.IdentityDtos.LinkedOAuthAccount;
import com.fleetflow.identity.IdentityDtos.LinkStartResponse;
import com.fleetflow.security.CurrentUser;

@RestController
@RequestMapping("/api/v1/me/oauth-accounts")
public class OAuthAccountController {

    private final OAuthAccountRepository accounts;
    private final OAuthAccountLinkService linking;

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
    public LinkStartResponse startGoogleLink() {
        String token = linking.startLink(CurrentUser.get().userId(), OAuthProvider.GOOGLE);
        String url = UriComponentsBuilder.fromPath("/oauth2/authorization/google")
                .queryParam("intent", "link")
                .queryParam("link_token", token)
                .build()
                .toUriString();
        return new LinkStartResponse(url);
    }
}
