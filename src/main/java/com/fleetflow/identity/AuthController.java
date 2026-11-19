package com.fleetflow.identity;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.fleetflow.identity.IdentityDtos.LoginRequest;
import com.fleetflow.identity.IdentityDtos.LoginResponse;
import com.fleetflow.identity.IdentityDtos.RegisterCompanyRequest;
import com.fleetflow.identity.IdentityDtos.SelectTenantRequest;
import com.fleetflow.security.CurrentUser;

import jakarta.validation.Valid;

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

    /** Switch workspace: issues a new token scoped to the chosen tenant after verifying active membership. */
    @PostMapping("/select-tenant")
    public LoginResponse select(@Valid @RequestBody SelectTenantRequest r) {
        return auth.selectTenant(CurrentUser.get(), r.tenantId());
    }

    /** Access tokens are short-lived and stateless; the client discards the token. Server-side revocation is post-MVP. */
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout() { }
}
