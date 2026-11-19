package com.fleetflow.common;

import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Tenant-scoped counters used for shipment and invoice references. */
@Service
public class SequenceService {
    public static final String SHIPMENT = "SHIPMENT";
    public static final String INVOICE = "INVOICE";

    private final TenantSequenceRepository repo;

    public SequenceService(TenantSequenceRepository repo) { this.repo = repo; }

    private static String key(UUID tenantId, String name) { return tenantId + ":" + name; }

    @Transactional
    public void initFor(UUID tenantId) {
        repo.save(new TenantSequence(key(tenantId, SHIPMENT)));
        repo.save(new TenantSequence(key(tenantId, INVOICE)));
    }

    @Transactional
    public long next(UUID tenantId, String name) {
        String k = key(tenantId, name);
        TenantSequence s = repo.lockById(k).orElseGet(() -> repo.saveAndFlush(new TenantSequence(k)));
        long value = s.getNextValue();
        s.setNextValue(value + 1);
        return value;
    }
}
