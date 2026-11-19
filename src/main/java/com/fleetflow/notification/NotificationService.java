package com.fleetflow.notification;

import com.fleetflow.common.Errors;
import com.fleetflow.common.PageResponse;
import com.fleetflow.security.CurrentUser;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class NotificationService {
    public record NotificationView(UUID id, String type, String title, String message, boolean read,
                                   String referenceType, String referenceId, Instant createdAt) {}

    private final NotificationRepository repo;

    public NotificationService(NotificationRepository repo) { this.repo = repo; }

    /** Joins the caller's transaction, so notifications are committed atomically with the business change. */
    public void notify(UUID tenantId, UUID userId, String type, String title, String message, String refType, Object refId) {
        if (userId == null) return;
        repo.save(new Notification(tenantId, userId, type, title, message, refType, refId == null ? null : refId.toString()));
    }

    @Transactional(readOnly = true)
    public PageResponse<NotificationView> mine(CurrentUser me, boolean unreadOnly, int page, int size) {
        var p = PageResponse.pageable(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
        var result = unreadOnly ? repo.findByTenantIdAndRecipientUserIdAndReadFalse(me.tenantId(), me.userId(), p)
                : repo.findByTenantIdAndRecipientUserId(me.tenantId(), me.userId(), p);
        return PageResponse.of(result, n -> view(n));
    }

    @Transactional
    public NotificationView markRead(CurrentUser me, UUID id) {
        Notification n = repo.findByIdAndTenantIdAndRecipientUserId(id, me.tenantId(), me.userId())
                .orElseThrow(() -> new Errors.NotFound("Notification not found"));
        n.markRead();
        return view(n);
    }

    private static NotificationView view(Notification n) {
        return new NotificationView(n.getId(), n.getType(), n.getTitle(), n.getMessage(), n.isRead(),
                n.getReferenceType(), n.getReferenceId(), n.getCreatedAt());
    }
}
