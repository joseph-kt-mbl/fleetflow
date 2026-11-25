package com.fleetflow.identity;

import com.fleetflow.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "app_users")
public class AppUser extends BaseEntity {
    @Column(nullable = false, unique = true) private String email;
    @Column(nullable = false) private String name;
    @Column(nullable = false) private String passwordHash;
    @Enumerated(EnumType.STRING) @Column(nullable = false) private UserStatus status = UserStatus.ACTIVE;
    @Column(nullable = false) private boolean platformAdmin;
    @Column(nullable = false) private Instant createdAt = Instant.now();
    /** Access tokens issued before this instant are rejected (set on password change/reset). */
    private Instant passwordChangedAt;
    /** Null until the user proves they own the mailbox (verification link, invitation link or password reset link). */
    private Instant emailVerifiedAt;

    protected AppUser() {}
    public AppUser(String email, String name, String passwordHash, boolean platformAdmin) {
        this.email = email; this.name = name; this.passwordHash = passwordHash; this.platformAdmin = platformAdmin;
    }

    public String getEmail() { return email; }
    public String getName() { return name; }
    public String getPasswordHash() { return passwordHash; }
    public UserStatus getStatus() { return status; }
    public void setStatus(UserStatus status) { this.status = status; }
    public boolean isPlatformAdmin() { return platformAdmin; }
    public Instant getPasswordChangedAt() { return passwordChangedAt; }
    public Instant getEmailVerifiedAt() { return emailVerifiedAt; }
    public boolean isEmailVerified() { return emailVerifiedAt != null; }
    public void markEmailVerified(Instant at) { if (emailVerifiedAt == null) emailVerifiedAt = at; }

    public void changePassword(String newPasswordHash) {
        this.passwordHash = newPasswordHash;
        this.passwordChangedAt = Instant.now();
    }
}
