package com.fleetflow.notification;

import com.fleetflow.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "notifications")
public class Notification extends BaseEntity {
    @Column(nullable = false) private UUID tenantId;
    @Column(nullable = false) private UUID recipientUserId;
    @Column(nullable = false) private String type;
    @Column(nullable = false) private String title;
    @Column(nullable = false) private String message;
    @Column(name = "is_read", nullable = false) private boolean read;
    private String referenceType;
    private String referenceId;
    @Column(nullable = false) private Instant createdAt = Instant.now();

    protected Notification() {}
    public Notification(UUID tenantId, UUID recipientUserId, String type, String title, String message,
                        String referenceType, String referenceId) {
        this.tenantId = tenantId; this.recipientUserId = recipientUserId; this.type = type;
        this.title = title; this.message = message; this.referenceType = referenceType; this.referenceId = referenceId;
    }

    public UUID getRecipientUserId() { return recipientUserId; }
    public String getType() { return type; }
    public String getTitle() { return title; }
    public String getMessage() { return message; }
    public boolean isRead() { return read; }
    public void markRead() { this.read = true; }
    public String getReferenceType() { return referenceType; }
    public String getReferenceId() { return referenceId; }
    public Instant getCreatedAt() { return createdAt; }
}
