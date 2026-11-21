package com.fleetflow.identity;

import com.fleetflow.identity.IdentityDtos.LoginRequest;
import com.fleetflow.identity.IdentityDtos.LoginResponse;
import com.fleetflow.identity.IdentityDtos.LogoutRequest;
import com.fleetflow.identity.IdentityDtos.RefreshRequest;
import com.fleetflow.identity.IdentityDtos.RegisterCompanyRequest;
import com.fleetflow.identity.IdentityDtos.SelectTenantRequest;
import com.fleetflow.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final AuthService auth;

    public AuthController(AuthService auth) { this.auth = auth; }

    @PostMapping("/register-company")
    @ResponseStatus(HttpStatus.CREATED)
    public LoginResponse register(@Valid @RequestBody RegisterCompanyRequest r) { return auth.registerCompany(r); }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest r) { return auth.login(r); }

    /** Public: authorised by possession of a valid, unused refresh token. Returns a NEW refresh token. */
    @PostMapping("/refresh")
    public LoginResponse refresh(@Valid @RequestBody RefreshRequest r) { return auth.refresh(r.refreshToken()); }

    /** Switch workspace: new session for the chosen tenant, the current one is ended. */
    @PostMapping("/select-tenant")
    public LoginResponse select(@Valid @RequestBody SelectTenantRequest r) {
        return auth.selectTenant(CurrentUser.get(), r.tenantId());
    }

    /**
     * Public and idempotent (always 204), so a client whose access token has already expired can still sign out
     * by sending its refresh token. If the request also carries a VALID access token, that session is ended too.
     * Do not send an expired access token in the Authorization header: it would be rejected before reaching here.
     */
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@RequestBody(required = false) LogoutRequest r) {
        if (r != null && r.refreshToken() != null && !r.refreshToken().isBlank()) {
            auth.logout(r.refreshToken());
        }
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        if (a != null && a.getPrincipal() instanceof Jwt) {
            CurrentUser me = CurrentUser.get();
            if (me.sessionId() != null) auth.logoutSession(me.sessionId());
        }
    }

    /** Sign out everywhere: ends every session of the current user. */
    @PostMapping("/logout-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logoutAll() { auth.logoutAll(CurrentUser.get()); }
}
