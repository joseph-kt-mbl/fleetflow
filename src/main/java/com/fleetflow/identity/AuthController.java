package com.fleetflow.identity;
import com.fleetflow.common.Errors;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.GetMapping;
import com.fleetflow.identity.AuthService.RegistrationOutcome;
import com.fleetflow.identity.EmailVerificationDtos.RegistrationPending;
import com.fleetflow.identity.IdentityDtos.LoginRequest;
import com.fleetflow.identity.IdentityDtos.LoginResponse;
import com.fleetflow.identity.IdentityDtos.LogoutRequest;
import com.fleetflow.identity.IdentityDtos.RefreshRequest;
import com.fleetflow.identity.IdentityDtos.RegisterCompanyRequest;
import com.fleetflow.identity.IdentityDtos.SelectTenantRequest;
import com.fleetflow.security.CurrentUser;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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

    /**
     * 201 with tokens when the workspace is active. 202 with a "verification required" notice (and no tokens) when
     * email verification is enabled and the owner's address is not verified yet.
     */
    @PostMapping("/register-company")
    public ResponseEntity<?> register(@Valid @RequestBody RegisterCompanyRequest r) {
        RegistrationOutcome outcome = auth.registerCompany(r);
        if (outcome.login() != null) {
            return ResponseEntity.status(HttpStatus.CREATED).body(outcome.login());
        }
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(new RegistrationPending("VERIFICATION_REQUIRED",
                "We sent a verification link to " + outcome.email() + ". Open it to activate your workspace.",
                outcome.tenantId(), outcome.email()));
    }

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

    @PostMapping("/oauth/exchange")
    public LoginResponse exchangeOAuthCode(
            @Valid @RequestBody IdentityDtos.OAuthExchangeRequest request
    ) {
        return auth.exchangeOAuthCode(request.code());
    }

    @GetMapping("/oauth/registration-details")
    public OAuthRegistrationDetails oauthRegistrationDetails(
            HttpSession session
    ) {
        String email = (String) session.getAttribute("google_registration_email");
        String name = (String) session.getAttribute("google_registration_name");

        if (email == null || name == null) {
            throw new Errors.Unauthorized("No pending Google registration");
        }

        return new OAuthRegistrationDetails(email, name);
    }

    public record OAuthRegistrationDetails(String email, String name) {}

    @PostMapping("/oauth/register-company")
    public LoginResponse registerCompanyWithGoogle(
            @Valid @RequestBody IdentityDtos.GoogleRegisterCompanyRequest request,
            HttpSession session
    ) {
        String subject = (String) session.getAttribute("google_registration_subject");
        String email = (String) session.getAttribute("google_registration_email");

        if (subject == null || email == null) {
            throw new Errors.Unauthorized("No pending Google registration");
        }

        LoginResponse response = auth.registerCompanyWithGoogle(request, subject, email);

        session.removeAttribute("google_registration_subject");
        session.removeAttribute("google_registration_email");
        session.removeAttribute("google_registration_name");

        return response;
    }
    /** Sign out everywhere: ends every session of the current user. */
    @PostMapping("/logout-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logoutAll() { auth.logoutAll(CurrentUser.get()); }
}
