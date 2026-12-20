package com.fleetflow.identity;

import java.time.Instant;

import com.fleetflow.common.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

@Entity
@Table(
    name = "oauth_accounts",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uq_oauth_provider_subject",
            columnNames = {"provider", "provider_subject"}
        ),
        @UniqueConstraint(
            name = "uq_oauth_user_provider",
            columnNames = {"user_id", "provider"}
        )
    }
)
public class OAuthAccount extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private AppUser user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private OAuthProvider provider;

    @Column(name = "provider_subject", nullable = false, length = 255)
    private String providerSubject;

    @Column(name = "provider_email", length = 254)
    private String providerEmail;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected OAuthAccount() {
    }

    public OAuthAccount(AppUser user, OAuthProvider provider, String providerSubject) {
        this(user, provider, providerSubject, null);
    }

    public OAuthAccount(AppUser user, OAuthProvider provider, String providerSubject, String providerEmail) {
        this.user = user;
        this.provider = provider;
        this.providerSubject = providerSubject;
        this.providerEmail = providerEmail;
        this.createdAt = Instant.now();
    }

    public AppUser getUser() { return user; }
    public void setUser(AppUser user) { this.user = user; }
    public OAuthProvider getProvider() { return provider; }
    public void setProvider(OAuthProvider provider) { this.provider = provider; }
    public String getProviderSubject() { return providerSubject; }
    public void setProviderSubject(String providerSubject) { this.providerSubject = providerSubject; }
    public String getProviderEmail() { return providerEmail; }
    public void setProviderEmail(String providerEmail) { this.providerEmail = providerEmail; }
    public Instant getCreatedAt() { return createdAt; }
}
