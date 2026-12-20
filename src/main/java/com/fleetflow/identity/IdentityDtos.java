package com.fleetflow.identity;

import com.fleetflow.security.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class IdentityDtos {
    private IdentityDtos() {}

    public record RegisterCompanyRequest(
            @NotBlank @Size(max = 150) String companyName,
            @Email @Size(max = 254) String contactEmail,
            @Size(max = 40) String contactPhone,
            @NotBlank @Size(max = 150) String ownerName,
            @NotBlank @Email @Size(max = 254) String ownerEmail,
            @NotBlank @Size(min = 10, max = 100) String password) {}

    public record GoogleRegisterCompanyRequest(
            @NotBlank @Size(max = 150) String companyName,
            @Email @Size(max = 254) String contactEmail,
            @Size(max = 40) String contactPhone,
            @NotBlank @Size(max = 150) String ownerName
    ) {}

    public record LoginRequest(@NotBlank @Email String email, @NotBlank String password, UUID tenantId) {}

    public record SelectTenantRequest(@NotNull UUID tenantId) {}

    /** accessToken is short-lived; refreshToken is single-use and is replaced on every /auth/refresh. */
    public record LoginResponse(String accessToken, String refreshToken, String tokenType, long expiresInSeconds,
                                UUID tenantId, Role role, boolean platformAdmin, List<MemberOf> workspaces) {}

    public record RefreshRequest(@NotBlank @Size(max = 200) String refreshToken) {}

    /** refreshToken is optional: logout with only an (expired) access token is impossible, so send the refresh token. */
    public record LogoutRequest(@Size(max = 200) String refreshToken) {}

    public record InviteRequest(@NotBlank @Email @Size(max = 254) String email, @NotNull Role role) {}

    /** The raw token is returned once; only its hash is stored. Deliver it to the invitee (email in a later release). */
    public record InvitationCreated(UUID id, String email, Role role, Instant expiresAt, String token) {}

    public record InvitationView(UUID id, String email, Role role, InvitationStatus status, Instant expiresAt, Instant createdAt) {}

    public record AcceptInvitationRequest(@NotBlank String token, @Size(max = 150) String name,
                                          @NotBlank @Size(min = 10, max = 100) String password) {}

    public record DeclineInvitationRequest(@NotBlank String token) {}

    public record MembershipUpdate(Role role, MembershipStatus status) {}

    public record TenantUpdate(@NotBlank @Size(max = 150) String name, @Email @Size(max = 254) String contactEmail,
                               @Size(max = 40) String contactPhone) {}

    public record TenantResponse(UUID id, String name, String contactEmail, String contactPhone, TenantStatus status, Instant createdAt) {
        public static TenantResponse from(Tenant t) {
            return new TenantResponse(t.getId(), t.getName(), t.getContactEmail(), t.getContactPhone(), t.getStatus(), t.getCreatedAt());
        }
    }

    public record MeResponse(UUID userId, String email, String name, UUID tenantId, Role role, boolean platformAdmin) {}
    public record OAuthExchangeRequest(
            @NotBlank String code
    ) {}

    public record LinkedOAuthAccount(OAuthProvider provider, String providerEmail, Instant linkedAt) {}

    public record LinkStartResponse(String authorizationUrl) {}

}
