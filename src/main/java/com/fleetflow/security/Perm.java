package com.fleetflow.security;

import java.util.Set;

/** Permission identifiers enforced with @PreAuthorize("hasAuthority('...')"). */
public final class Perm {
    private Perm() {}

    public static final String TENANT_UPDATE = "tenant:update";
    public static final String MEMBERSHIP_MANAGE = "membership:manage";
    public static final String VEHICLE_READ = "vehicle:read";
    public static final String VEHICLE_CREATE = "vehicle:create";
    public static final String VEHICLE_UPDATE = "vehicle:update";
    public static final String DRIVER_READ = "driver:read";
    public static final String DRIVER_CREATE = "driver:create";
    public static final String DRIVER_UPDATE = "driver:update";
    public static final String CUSTOMER_READ = "customer:read";
    public static final String CUSTOMER_CREATE = "customer:create";
    public static final String CUSTOMER_UPDATE = "customer:update";
    public static final String SHIPMENT_READ = "shipment:read";
    public static final String SHIPMENT_CREATE = "shipment:create";
    public static final String SHIPMENT_UPDATE = "shipment:update";
    public static final String SHIPMENT_CANCEL = "shipment:cancel";
    public static final String SHIPMENT_ASSIGN = "shipment:assign";
    public static final String SHIPMENT_UPDATE_STATUS = "shipment:update_status";
    public static final String DISPATCH_READ = "dispatch:read";
    public static final String INVOICE_READ = "invoice:read";
    public static final String INVOICE_ISSUE = "invoice:issue";
    public static final String INVOICE_UPDATE_PAYMENT = "invoice:update_payment";
    public static final String ANALYTICS_READ = "analytics:read";
    public static final String AUDIT_READ = "audit:read";
    public static final String PLATFORM_ADMIN = "platform:admin";

    public static final Set<String> TENANT_ALL = Set.of(
            TENANT_UPDATE, MEMBERSHIP_MANAGE, VEHICLE_READ, VEHICLE_CREATE, VEHICLE_UPDATE,
            DRIVER_READ, DRIVER_CREATE, DRIVER_UPDATE, CUSTOMER_READ, CUSTOMER_CREATE, CUSTOMER_UPDATE,
            SHIPMENT_READ, SHIPMENT_CREATE, SHIPMENT_UPDATE, SHIPMENT_CANCEL, SHIPMENT_ASSIGN,
            SHIPMENT_UPDATE_STATUS, DISPATCH_READ, INVOICE_READ, INVOICE_ISSUE, INVOICE_UPDATE_PAYMENT,
            ANALYTICS_READ, AUDIT_READ);
}
