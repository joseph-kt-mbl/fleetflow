package com.fleetflow.security;

import java.util.Set;

/** Company roles. One role per membership in the MVP. */
public enum Role {
    COMPANY_OWNER(Perm.TENANT_ALL),
    COMPANY_ADMIN(Perm.TENANT_ALL),
    FLEET_MANAGER(Set.of(Perm.VEHICLE_READ, Perm.VEHICLE_CREATE, Perm.VEHICLE_UPDATE,
            Perm.DRIVER_READ, Perm.DRIVER_CREATE, Perm.DRIVER_UPDATE,
            Perm.CUSTOMER_READ, Perm.SHIPMENT_READ, Perm.DISPATCH_READ, Perm.ANALYTICS_READ)),
    DISPATCHER(Set.of(Perm.SHIPMENT_READ, Perm.SHIPMENT_CREATE, Perm.SHIPMENT_UPDATE, Perm.SHIPMENT_CANCEL,
            Perm.SHIPMENT_ASSIGN, Perm.SHIPMENT_UPDATE_STATUS,
            Perm.CUSTOMER_READ, Perm.CUSTOMER_CREATE, Perm.CUSTOMER_UPDATE,
            Perm.VEHICLE_READ, Perm.DRIVER_READ, Perm.DISPATCH_READ, Perm.ANALYTICS_READ)),
    DRIVER(Set.of(Perm.SHIPMENT_UPDATE_STATUS)),
    FINANCE_MANAGER(Set.of(Perm.INVOICE_READ, Perm.INVOICE_ISSUE, Perm.INVOICE_UPDATE_PAYMENT,
            Perm.SHIPMENT_READ, Perm.CUSTOMER_READ, Perm.ANALYTICS_READ)),
    CUSTOMER_USER(Set.of(Perm.SHIPMENT_READ));

    private final Set<String> permissions;

    Role(Set<String> permissions) { this.permissions = permissions; }

    public Set<String> permissions() { return permissions; }
}
