package com.fleetflow.platform;

import com.fleetflow.common.audit.AuditService;
import com.fleetflow.common.Errors;
import com.fleetflow.common.PageResponse;
import com.fleetflow.identity.Tenant;
import com.fleetflow.identity.TenantRepository;
import com.fleetflow.identity.TenantStatus;
import com.fleetflow.security.CurrentUser;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

/**
 * Platform administration. Exposes tenant operational metadata only (never tenant business data) and
 * uses tokens that carry no tenant claim, so it cannot reach tenant-scoped endpoints.
 */
@RestController
@RequestMapping("/api/v1/platform")
@PreAuthorize("hasAuthority('platform:admin')")
public class PlatformController {
    public record PlatformTenantView(UUID id, String name, TenantStatus status, Instant createdAt) {}

    private final TenantRepository tenants;
    private final AuditService audit;

    public PlatformController(TenantRepository tenants, AuditService audit) { this.tenants = tenants; this.audit = audit; }

    @GetMapping("/tenants")
    @Transactional(readOnly = true)
    public PageResponse<PlatformTenantView> list(@RequestParam(defaultValue = "0") int page,
                                                 @RequestParam(defaultValue = "20") int size) {
        return PageResponse.of(tenants.findAll(PageResponse.pageable(page, size, Sort.by("createdAt"))),
                t -> new PlatformTenantView(t.getId(), t.getName(), t.getStatus(), t.getCreatedAt()));
    }

    @PostMapping("/tenants/{id}/suspend")
    @Transactional
    public PlatformTenantView suspend(@PathVariable UUID id) { return setStatus(id, TenantStatus.SUSPENDED); }

    @PostMapping("/tenants/{id}/reactivate")
    @Transactional
    public PlatformTenantView reactivate(@PathVariable UUID id) { return setStatus(id, TenantStatus.ACTIVE); }

    private PlatformTenantView setStatus(UUID id, TenantStatus status) {
        Tenant t = tenants.findById(id).orElseThrow(() -> new Errors.NotFound("Tenant not found"));
        t.setStatus(status);
        audit.record(t.getId(), CurrentUser.get().userId(), "TENANT_" + status, "Tenant", t.getId(), t.getName());
        return new PlatformTenantView(t.getId(), t.getName(), t.getStatus(), t.getCreatedAt());
    }
}
