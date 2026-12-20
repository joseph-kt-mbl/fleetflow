package com.fleetflow.fleet;

import com.fleetflow.common.audit.AuditService;
import com.fleetflow.identity.MembershipActivated;
import com.fleetflow.security.Role;
import java.time.LocalDate;
import java.util.Locale;
import java.util.UUID;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gives every DRIVER member a usable driver record as soon as the role is granted, so dispatch can offer
 * them work without the fleet manager creating the record by hand first.
 *
 * <p>Runs synchronously inside the publisher's transaction: if provisioning fails, the role change rolls back.
 * It is idempotent (accepting twice, or a role update, never duplicates a driver) and links an existing
 * unlinked driver with the same email instead of creating a second one.
 */
@Component
public class DriverProvisioningListener {
    private static final int PROVISIONAL_EXPIRY_MONTHS = 12;
    private static final int NAME_MAX = 60;

    private final DriverRepository drivers;
    private final AuditService audit;

    public DriverProvisioningListener(DriverRepository drivers, AuditService audit) {
        this.drivers = drivers;
        this.audit = audit;
    }

    @EventListener
    @Transactional
    public void onMembershipActivated(MembershipActivated e) {
        if (e.role() != Role.DRIVER) return;
        if (drivers.findByTenantIdAndUserId(e.tenantId(), e.userId()).isPresent()) return;

        Driver d = drivers
                .findFirstByTenantIdAndEmailIgnoreCaseAndUserIdIsNull(e.tenantId(), e.email())
                .orElseGet(() -> {
                    String[] name = splitName(e.name());
                    return new Driver(e.tenantId(), e.userId(), name[0], name[1], null, e.email(),
                            nextProvisionalLicense(e.tenantId()), LocalDate.now().plusMonths(PROVISIONAL_EXPIRY_MONTHS));
                });
        d.setUserId(e.userId());
        drivers.save(d);
        audit.record(e.tenantId(), e.userId(), "DRIVER_PROVISIONED", "Driver", d.getId(), e.email());
    }

    /** Unique per tenant, matches the uq_driver_license constraint. */
    private String nextProvisionalLicense(UUID tenantId) {
        String license;
        do {
            license = Driver.PROVISIONAL_LICENSE_PREFIX
                    + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        } while (drivers.existsByTenantIdAndLicenseNumber(tenantId, license));
        return license;
    }

    /** "Mila Kok" -> ["Mila", "Kok"]; a single token stays in the first name. */
    static String[] splitName(String name) {
        String trimmed = name == null ? "" : name.trim().replaceAll("\\s+", " ");
        if (trimmed.isEmpty()) return new String[]{"Driver", ""};
        int space = trimmed.indexOf(' ');
        String first = space < 0 ? trimmed : trimmed.substring(0, space);
        String last = space < 0 ? "" : trimmed.substring(space + 1);
        return new String[]{cut(first), cut(last)};
    }

    private static String cut(String value) {
        return value.length() <= NAME_MAX ? value : value.substring(0, NAME_MAX);
    }
}
