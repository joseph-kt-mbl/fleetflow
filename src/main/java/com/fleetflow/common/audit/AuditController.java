package com.fleetflow.common.audit;

import com.fleetflow.common.PageResponse;
import com.fleetflow.security.CurrentUser;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/audit")
public class AuditController {
    public record AuditView(UUID id, UUID actorUserId, String action, String targetType, String targetId,
                            String details, Instant createdAt) {}

    private final AuditRepository repo;

    public AuditController(AuditRepository repo) { this.repo = repo; }

    @GetMapping
    @PreAuthorize("hasAuthority('audit:read')")
    public PageResponse<AuditView> list(@RequestParam(defaultValue = "0") int page,
                                        @RequestParam(defaultValue = "20") int size) {
        CurrentUser me = CurrentUser.require();
        return PageResponse.of(
                repo.findByTenantId(me.tenantId(), PageResponse.pageable(page, size, Sort.by(Sort.Direction.DESC, "createdAt"))),
                a -> new AuditView(a.getId(), a.getActorUserId(), a.getAction(), a.getTargetType(),
                        a.getTargetId(), a.getDetails(), a.getCreatedAt()));
    }
}
