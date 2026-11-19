-- FleetFlow MVP schema (portable across PostgreSQL and H2 in PostgreSQL mode).
-- Shared schema multi-tenancy: every tenant-owned table carries tenant_id and
-- cross-table relations use composite (tenant_id, id) foreign keys so a relation can never cross tenants.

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
  invited_by UUID NOT NULL,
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
  contact_name VARCHAR(120),
  email VARCHAR(254),
  phone VARCHAR(40),
  status VARCHAR(20) NOT NULL,
  created_at TIMESTAMP WITH TIME ZONE NOT NULL,
  updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
  version BIGINT NOT NULL DEFAULT 0,
  CONSTRAINT uq_customer_tenant_id UNIQUE (tenant_id, id)
);
CREATE INDEX ix_customers_tenant ON customers (tenant_id, status);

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
  created_by UUID NOT NULL,
  created_at TIMESTAMP WITH TIME ZONE NOT NULL,
  updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
  delivered_at TIMESTAMP WITH TIME ZONE,
  version BIGINT NOT NULL DEFAULT 0,
  CONSTRAINT uq_shipment_ref UNIQUE (tenant_id, reference),
  CONSTRAINT uq_shipment_tenant_id UNIQUE (tenant_id, id),
  CONSTRAINT fk_shipment_customer FOREIGN KEY (tenant_id, customer_id) REFERENCES customers (tenant_id, id)
);
CREATE INDEX ix_shipments_status ON shipments (tenant_id, status, created_at);
CREATE INDEX ix_shipments_customer ON shipments (tenant_id, customer_id);

CREATE TABLE shipment_status_history (
  id UUID PRIMARY KEY,
  tenant_id UUID NOT NULL REFERENCES tenants (id),
  shipment_id UUID NOT NULL,
  from_status VARCHAR(20),
  to_status VARCHAR(20) NOT NULL,
  actor_user_id UUID,
  note VARCHAR(500),
  changed_at TIMESTAMP WITH TIME ZONE NOT NULL,
  version BIGINT NOT NULL DEFAULT 0,
  CONSTRAINT fk_history_shipment FOREIGN KEY (tenant_id, shipment_id) REFERENCES shipments (tenant_id, id)
);
CREATE INDEX ix_history_shipment ON shipment_status_history (tenant_id, shipment_id, changed_at);

CREATE TABLE assignments (
  id UUID PRIMARY KEY,
  tenant_id UUID NOT NULL REFERENCES tenants (id),
  shipment_id UUID NOT NULL,
  driver_id UUID NOT NULL,
  vehicle_id UUID NOT NULL,
  planned_start TIMESTAMP WITH TIME ZONE NOT NULL,
  planned_end TIMESTAMP WITH TIME ZONE NOT NULL,
  status VARCHAR(20) NOT NULL,
  assigned_by UUID NOT NULL,
  assigned_at TIMESTAMP WITH TIME ZONE NOT NULL,
  cancel_reason VARCHAR(500),
  updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
  version BIGINT NOT NULL DEFAULT 0,
  CONSTRAINT ck_assignment_window CHECK (planned_start < planned_end),
  CONSTRAINT fk_assignment_shipment FOREIGN KEY (tenant_id, shipment_id) REFERENCES shipments (tenant_id, id),
  CONSTRAINT fk_assignment_driver FOREIGN KEY (tenant_id, driver_id) REFERENCES drivers (tenant_id, id),
  CONSTRAINT fk_assignment_vehicle FOREIGN KEY (tenant_id, vehicle_id) REFERENCES vehicles (tenant_id, id)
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
  CONSTRAINT fk_location_shipment FOREIGN KEY (tenant_id, shipment_id) REFERENCES shipments (tenant_id, id)
);
CREATE INDEX ix_location_shipment ON location_observations (tenant_id, shipment_id, observed_at);

CREATE TABLE invoices (
  id UUID PRIMARY KEY,
  tenant_id UUID NOT NULL REFERENCES tenants (id),
  invoice_number VARCHAR(30) NOT NULL,
  customer_id UUID NOT NULL,
  shipment_id UUID NOT NULL,
  currency VARCHAR(3) NOT NULL,
  amount NUMERIC(14,2) NOT NULL,
  paid_amount NUMERIC(14,2) NOT NULL,
  issue_date DATE NOT NULL,
  due_date DATE NOT NULL,
  payment_status VARCHAR(20) NOT NULL,
  created_by UUID NOT NULL,
  created_at TIMESTAMP WITH TIME ZONE NOT NULL,
  updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
  version BIGINT NOT NULL DEFAULT 0,
  CONSTRAINT uq_invoice_number UNIQUE (tenant_id, invoice_number),
  CONSTRAINT uq_invoice_shipment UNIQUE (tenant_id, shipment_id),
  CONSTRAINT fk_invoice_customer FOREIGN KEY (tenant_id, customer_id) REFERENCES customers (tenant_id, id),
  CONSTRAINT fk_invoice_shipment FOREIGN KEY (tenant_id, shipment_id) REFERENCES shipments (tenant_id, id)
);
CREATE INDEX ix_invoices_payment ON invoices (tenant_id, payment_status);

CREATE TABLE notifications (
  id UUID PRIMARY KEY,
  tenant_id UUID NOT NULL REFERENCES tenants (id),
  recipient_user_id UUID NOT NULL,
  type VARCHAR(40) NOT NULL,
  title VARCHAR(200) NOT NULL,
  message VARCHAR(1000) NOT NULL,
  is_read BOOLEAN NOT NULL DEFAULT FALSE,
  reference_type VARCHAR(40),
  reference_id VARCHAR(64),
  created_at TIMESTAMP WITH TIME ZONE NOT NULL,
  version BIGINT NOT NULL DEFAULT 0
);
CREATE INDEX ix_notifications_recipient ON notifications (tenant_id, recipient_user_id, created_at);

CREATE TABLE audit_records (
  id UUID PRIMARY KEY,
  tenant_id UUID,
  actor_user_id UUID,
  action VARCHAR(60) NOT NULL,
  target_type VARCHAR(40),
  target_id VARCHAR(64),
  details VARCHAR(500),
  created_at TIMESTAMP WITH TIME ZONE NOT NULL,
  version BIGINT NOT NULL DEFAULT 0
);
CREATE INDEX ix_audit_tenant ON audit_records (tenant_id, created_at);
