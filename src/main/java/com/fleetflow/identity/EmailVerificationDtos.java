package com.fleetflow.identity;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public final class EmailVerificationDtos {
    private EmailVerificationDtos() {}

    public record VerifyEmailRequest(@NotBlank @Size(max = 200) String token) {}

    public record ResendVerificationRequest(@NotBlank @Email @Size(max = 254) String email) {}

    /** Answer to a registration that needs email verification: no tokens are issued yet. */
    public record RegistrationPending(String status, String message, UUID tenantId, String email) {}
}
