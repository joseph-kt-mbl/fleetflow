-- FleetFlow consolidated schema
-- Consolidates V1__init.sql through V5__email_verification.sql.
-- Target: PostgreSQL. H2 PostgreSQL-mode compatibility should be verified against
-- the exact H2 version before using this as a Flyway migration.
--
-- Architecture reflected here:
--   * Shared-schema multi-tenancy; tenant-owned records carry tenant_id.
--   * Invoice belongs to exactly one shipment; customer and tenant are derived
--     through shipment -> customer. invoices therefore has no tenant_id/customer_id.
--   * Customer contacts and addresses are separate dependent records.
--   * Shipment pickup/destination text is a snapshot; saved-address IDs are
--     optional provenance references and intentionally have no FK.
--   * User references point to app_users where the column represents a user.
--   * Notification/audit target references are polymorphic and have no FK.

CREATE TABLE tenants (
    id UUID PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    contact_email VARCHAR(254),
    contact_phone VARCHAR(40),
    status VARCHAR(20) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE app_users (
    id UUID PRIMARY KEY,
    email VARCHAR(254) NOT NULL UNIQUE,
    name VARCHAR(150) NOT NULL,
    password_hash VARCHAR(200) NOT NULL,
    status VARCHAR(20) NOT NULL,
    platform_admin BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    password_changed_at TIMESTAMP WITH TIME ZONE,
    email_verified_at TIMESTAMP WITH TIME ZONE,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE TABLE memberships (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL REFERENCES tenants (id),
    user_id UUID NOT NULL REFERENCES app_users (id),
    role VARCHAR(30) NOT NULL,
    status VARCHAR(20) NOT NULL,
    joined_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_membership UNIQUE (tenant_id, user_id)
);

CREATE INDEX ix_memberships_user ON memberships (user_id);

CREATE TABLE invitations (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL REFERENCES tenants (id),
    email VARCHAR(254) NOT NULL,
    role VARCHAR(30) NOT NULL,
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    status VARCHAR(20) NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    invited_by UUID NOT NULL REFERENCES app_users (id),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX ix_invitations_tenant ON invitations (tenant_id, created_at);

CREATE TABLE tenant_sequences (
    id VARCHAR(80) PRIMARY KEY,
    next_value BIGINT NOT NULL
);

CREATE TABLE vehicles (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL REFERENCES tenants (id),
    registration_number VARCHAR(32) NOT NULL,
    make VARCHAR(60) NOT NULL,
    model VARCHAR(60) NOT NULL,
    type VARCHAR(20) NOT NULL,
    capacity_kg NUMERIC(12,2),
    capacity_volume NUMERIC(12,2),
    status VARCHAR(20) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_vehicle_reg UNIQUE (tenant_id, registration_number),
    CONSTRAINT uq_vehicle_tenant_id UNIQUE (tenant_id, id)
);

CREATE INDEX ix_vehicles_status ON vehicles (tenant_id, status);

CREATE TABLE drivers (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL REFERENCES tenants (id),
    user_id UUID REFERENCES app_users (id),
    first_name VARCHAR(60) NOT NULL,
    last_name VARCHAR(60) NOT NULL,
    phone VARCHAR(40),
    email VARCHAR(254),
    license_number VARCHAR(40) NOT NULL,
    license_expiry DATE NOT NULL,
    status VARCHAR(20) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_driver_license UNIQUE (tenant_id, license_number),
    CONSTRAINT uq_driver_tenant_id UNIQUE (tenant_id, id)
);

CREATE INDEX ix_drivers_status ON drivers (tenant_id, status);
CREATE INDEX ix_drivers_user ON drivers (tenant_id, user_id);

CREATE TABLE customers (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL REFERENCES tenants (id),
    user_id UUID REFERENCES app_users (id),
    name VARCHAR(150) NOT NULL,
    status VARCHAR(20) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_customer_tenant_id UNIQUE (tenant_id, id)
);

CREATE INDEX ix_customers_tenant ON customers (tenant_id, status);

CREATE TABLE customer_contacts (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL REFERENCES tenants (id),
    customer_id UUID NOT NULL,
    name VARCHAR(150) NOT NULL,
    job_title VARCHAR(100),
    email VARCHAR(254),
    phone VARCHAR(40),
    is_primary BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_contact_customer
        FOREIGN KEY (tenant_id, customer_id)
        REFERENCES customers (tenant_id, id)
);

CREATE INDEX ix_contacts_customer ON customer_contacts (tenant_id, customer_id);

-- PostgreSQL-only partial unique index: uncomment/use for PostgreSQL deployments
-- to guarantee at most one primary contact per customer at the database level.
-- H2 does not consistently support PostgreSQL partial-index syntax.
-- CREATE UNIQUE INDEX uq_customer_contacts_one_primary
--     ON customer_contacts (tenant_id, customer_id)
--     WHERE is_primary = TRUE;
--
-- Exactly one primary contact (at least one and no more than one) also requires
-- transactional application logic when a customer and its first contact are created
-- and whenever the primary contact is changed.

CREATE TABLE customer_addresses (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL REFERENCES tenants (id),
    customer_id UUID NOT NULL,
    label VARCHAR(100) NOT NULL,
    purpose VARCHAR(10) NOT NULL,
    address VARCHAR(255) NOT NULL,
    city VARCHAR(100) NOT NULL,
    country VARCHAR(100) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_address_customer
        FOREIGN KEY (tenant_id, customer_id)
        REFERENCES customers (tenant_id, id)
);

CREATE INDEX ix_addresses_customer ON customer_addresses (tenant_id, customer_id);

CREATE TABLE shipments (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL REFERENCES tenants (id),
    reference VARCHAR(30) NOT NULL,
    customer_id UUID NOT NULL,
    pickup_address VARCHAR(255) NOT NULL,
    pickup_city VARCHAR(100) NOT NULL,
    pickup_country VARCHAR(100) NOT NULL,
    destination_address VARCHAR(255) NOT NULL,
    destination_city VARCHAR(100) NOT NULL,
    destination_country VARCHAR(100) NOT NULL,
    cargo_description VARCHAR(1000) NOT NULL,
    weight_kg NUMERIC(12,2),
    volume NUMERIC(12,2),
    requested_pickup_at TIMESTAMP WITH TIME ZONE NOT NULL,
    requested_delivery_by TIMESTAMP WITH TIME ZONE NOT NULL,
    status VARCHAR(20) NOT NULL,
    created_by UUID NOT NULL REFERENCES app_users (id),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    delivered_at TIMESTAMP WITH TIME ZONE,
    pickup_address_id UUID,
    destination_address_id UUID,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_shipment_ref UNIQUE (tenant_id, reference),
    CONSTRAINT uq_shipment_tenant_id UNIQUE (tenant_id, id),
    CONSTRAINT fk_shipment_customer
        FOREIGN KEY (tenant_id, customer_id)
        REFERENCES customers (tenant_id, id)
);

CREATE INDEX ix_shipments_status ON shipments (tenant_id, status, created_at);
CREATE INDEX ix_shipments_customer ON shipments (tenant_id, customer_id);

CREATE TABLE shipment_status_history (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL REFERENCES tenants (id),
    shipment_id UUID NOT NULL,
    from_status VARCHAR(20),
    to_status VARCHAR(20) NOT NULL,
    actor_user_id UUID REFERENCES app_users (id),
    note VARCHAR(500),
    changed_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_history_shipment
        FOREIGN KEY (tenant_id, shipment_id)
        REFERENCES shipments (tenant_id, id)
);

CREATE INDEX ix_history_shipment
    ON shipment_status_history (tenant_id, shipment_id, changed_at);

CREATE TABLE assignments (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL REFERENCES tenants (id),
    shipment_id UUID NOT NULL,
    driver_id UUID NOT NULL,
    vehicle_id UUID NOT NULL,
    planned_start TIMESTAMP WITH TIME ZONE NOT NULL,
    planned_end TIMESTAMP WITH TIME ZONE NOT NULL,
    status VARCHAR(20) NOT NULL,
    assigned_by UUID NOT NULL REFERENCES app_users (id),
    assigned_at TIMESTAMP WITH TIME ZONE NOT NULL,
    cancel_reason VARCHAR(500),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT ck_assignment_window CHECK (planned_start < planned_end),
    CONSTRAINT fk_assignment_shipment
        FOREIGN KEY (tenant_id, shipment_id)
        REFERENCES shipments (tenant_id, id),
    CONSTRAINT fk_assignment_driver
        FOREIGN KEY (tenant_id, driver_id)
        REFERENCES drivers (tenant_id, id),
    CONSTRAINT fk_assignment_vehicle
        FOREIGN KEY (tenant_id, vehicle_id)
        REFERENCES vehicles (tenant_id, id)
);

CREATE INDEX ix_assignments_shipment ON assignments (tenant_id, shipment_id, status);
CREATE INDEX ix_assignments_driver ON assignments (tenant_id, driver_id, status);
CREATE INDEX ix_assignments_vehicle ON assignments (tenant_id, vehicle_id, status);

CREATE TABLE location_observations (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL REFERENCES tenants (id),
    shipment_id UUID NOT NULL,
    vehicle_id UUID,
    latitude DOUBLE PRECISION NOT NULL,
    longitude DOUBLE PRECISION NOT NULL,
    accuracy_m DOUBLE PRECISION,
    source VARCHAR(30) NOT NULL,
    observed_at TIMESTAMP WITH TIME ZONE NOT NULL,
    recorded_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_location_shipment
        FOREIGN KEY (tenant_id, shipment_id)
        REFERENCES shipments (tenant_id, id),
    CONSTRAINT fk_location_vehicle
        FOREIGN KEY (tenant_id, vehicle_id)
        REFERENCES vehicles (tenant_id, id)
);

CREATE INDEX ix_location_shipment
    ON location_observations (tenant_id, shipment_id, observed_at);

CREATE TABLE invoices (
    id UUID PRIMARY KEY,
    invoice_number VARCHAR(30) NOT NULL UNIQUE,
    shipment_id UUID NOT NULL UNIQUE REFERENCES shipments (id),
    currency VARCHAR(3) NOT NULL,
    amount NUMERIC(14,2) NOT NULL,
    paid_amount NUMERIC(14,2) NOT NULL DEFAULT 0,
    issue_date DATE NOT NULL,
    due_date DATE NOT NULL,
    payment_status VARCHAR(20) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT ck_invoice_amount_nonnegative CHECK (amount >= 0),
    CONSTRAINT ck_invoice_paid_amount_nonnegative CHECK (paid_amount >= 0),
    CONSTRAINT ck_invoice_paid_not_over_amount CHECK (paid_amount <= amount),
    CONSTRAINT ck_invoice_dates CHECK (due_date >= issue_date)
);

CREATE INDEX ix_invoices_payment ON invoices (payment_status);

CREATE TABLE notifications (
    id UUID PRIMARY KEY,
    tenant_id UUID NOT NULL REFERENCES tenants (id),
    recipient_user_id UUID NOT NULL REFERENCES app_users (id),
    type VARCHAR(40) NOT NULL,
    title VARCHAR(200) NOT NULL,
    message VARCHAR(1000) NOT NULL,
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    reference_type VARCHAR(40),
    reference_id VARCHAR(64),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX ix_notifications_recipient
    ON notifications (tenant_id, recipient_user_id, created_at);

CREATE TABLE audit_records (
    id UUID PRIMARY KEY,
    tenant_id UUID REFERENCES tenants (id),
    actor_user_id UUID REFERENCES app_users (id),
    action VARCHAR(60) NOT NULL,
    target_type VARCHAR(40),
    target_id VARCHAR(64),
    details VARCHAR(500),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX ix_audit_tenant ON audit_records (tenant_id, created_at);

CREATE TABLE password_reset_tokens (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app_users (id),
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    used_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX ix_reset_tokens_user ON password_reset_tokens (user_id, created_at);

CREATE TABLE auth_sessions (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app_users (id),
    tenant_id UUID REFERENCES tenants (id),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    revoked_at TIMESTAMP WITH TIME ZONE,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT ck_session_expiry CHECK (expires_at > created_at)
);

CREATE INDEX ix_sessions_user ON auth_sessions (user_id, revoked_at);

CREATE TABLE refresh_tokens (
    id UUID PRIMARY KEY,
    session_id UUID NOT NULL REFERENCES auth_sessions (id),
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    used_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT ck_refresh_token_expiry CHECK (expires_at > created_at)
);

CREATE INDEX ix_refresh_session ON refresh_tokens (session_id);

CREATE TABLE email_verification_tokens (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES app_users (id),
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    used_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT ck_verification_token_expiry CHECK (expires_at > created_at)
);

CREATE INDEX ix_verification_user ON email_verification_tokens (user_id, created_at);
