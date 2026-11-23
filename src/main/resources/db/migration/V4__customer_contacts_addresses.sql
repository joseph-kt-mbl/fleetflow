-- FR-CUS-02 (several contact persons) and FR-CUS-03 (saved addresses).
-- Shipments keep a SNAPSHOT of the address text (decision D1); the optional *_address_id only records
-- which saved address it was copied from (logical link validated by the service, no foreign key).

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
  CONSTRAINT fk_contact_customer FOREIGN KEY (tenant_id, customer_id) REFERENCES customers (tenant_id, id)
);
CREATE INDEX ix_contacts_customer ON customer_contacts (tenant_id, customer_id);

-- CREATE UNIQUE INDEX uq_customer_contacts_one_primary
-- ON customer_contacts (tenant_id, customer_id)
-- WHERE is_primary = TRUE;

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
  CONSTRAINT fk_address_customer FOREIGN KEY (tenant_id, customer_id) REFERENCES customers (tenant_id, id)
);
CREATE INDEX ix_addresses_customer ON customer_addresses (tenant_id, customer_id);

ALTER TABLE shipments ADD COLUMN pickup_address_id UUID;
ALTER TABLE shipments ADD COLUMN destination_address_id UUID;
