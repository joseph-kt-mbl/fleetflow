package com.fleetflow.identity;

import com.fleetflow.common.audit.AuditService;
import com.fleetflow.common.Errors;
import com.fleetflow.identity.IdentityDtos.TenantResponse;
import com.fleetflow.identity.IdentityDtos.TenantUpdate;
import com.fleetflow.security.CurrentUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TenantService {
    private final TenantRepository tenants;
    private final AuditService audit;

    public TenantService(TenantRepository tenants, AuditService audit) { this.tenants = tenants; this.audit = audit; }

    @Transactional(readOnly = true)
    public TenantResponse current(CurrentUser me) {
        return TenantResponse.from(tenants.findById(me.tenantId()).orElseThrow(() -> new Errors.NotFound("Company not found")));
    }

    @Transactional
    public TenantResponse update(CurrentUser me, TenantUpdate r) {
        Tenant t = tenants.findById(me.tenantId()).orElseThrow(() -> new Errors.NotFound("Company not found"));
        t.setName(r.name().trim());
        t.setContactEmail(r.contactEmail());
        t.setContactPhone(r.contactPhone());
        audit.record(t.getId(), me.userId(), "TENANT_UPDATED", "Tenant", t.getId(), t.getName());
        return TenantResponse.from(t);
    }
}
