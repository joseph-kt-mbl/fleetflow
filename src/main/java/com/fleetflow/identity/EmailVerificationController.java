package com.fleetflow.identity;

import com.fleetflow.identity.EmailVerificationDtos.ResendVerificationRequest;
import com.fleetflow.identity.EmailVerificationDtos.VerifyEmailRequest;
import com.fleetflow.identity.PasswordResetDtos.MessageResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Public endpoints (see SecurityConfig). */
@RestController
@RequestMapping("/api/v1/auth")
public class EmailVerificationController {
    private final EmailVerificationService service;

    public EmailVerificationController(EmailVerificationService service) { this.service = service; }

    /** Opens the emailed link's token. 204 on success; invalid, used or expired -> 409. */
    @PostMapping("/verify-email")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void verify(@Valid @RequestBody VerifyEmailRequest r) { service.verify(r.token()); }

    /** Always 202 with the same message (no account enumeration); one email per account per minute. */
    @PostMapping("/resend-verification")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public MessageResponse resend(@Valid @RequestBody ResendVerificationRequest r) {
        service.resend(r.email());
        return new MessageResponse("If that account exists and is not verified yet, a new verification link has been sent.");
    }
}
