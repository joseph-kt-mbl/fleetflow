# FleetFlow MVP

Multi-tenant logistics and fleet-management SaaS: **Spring Boot 4.1.2 · Java 25 · Spring Security 7 (JWT) · Spring Data JPA/Hibernate · Flyway · PostgreSQL**.

> **Status:** written against the FleetFlow specification (docs 01-10). It was authored without access to a Java 25 / Maven Central
> build environment, so it has **not been compiled or run yet**. Run `mvn verify` first; if the compiler or the test flags anything,
> it will be a small fix (most likely an import path that moved in Boot 4 / Spring Security 7).

## Architecture decision for the MVP

The specification proposes microservices but warns against splitting too early. This MVP is a **modular monolith**: one deployable,
one package per domain boundary from doc 05, with the same ownership rules:

| Package | Spec service | Notes |
|---|---|---|
| `identity` (+ `security`, `platform`) | Identity | tenants, users, memberships, invitations, JWT auth, platform admin |
| `fleet` | Fleet | vehicles, drivers |
| `customer` | Customer (inside Shipment for MVP) | customers |
| `shipment` | Shipment | shipments, lifecycle state machine, status history |
| `dispatch` | Dispatch | assignments, conflict detection, reassign/cancel |
| `tracking` | Tracking | driver status updates, locations, tracking view |
| `billing` | Billing | invoices, payment status |
| `notification` | Notification | in-app notifications from domain events |
| `analytics` | Analytics | tenant-scoped indicators |
| `audit` | Audit | append-only audit trail |

Modules talk to each other through service classes and **Spring application events** (`ShipmentStatusChanged`, `AssignmentCreated`,
`AssignmentCancelled`) published in the same transaction. These are the seams where Kafka + a transactional outbox plug in when a
module is extracted into its own service.

## Run

Requires JDK 25 and Maven 3.9+.

```bash
mvn spring-boot:run                       # in-memory H2 (PostgreSQL mode), zero setup
mvn verify                                # unit + end-to-end test
docker compose up --build                 # PostgreSQL + app on :8080
```

| Variable | Purpose |
|---|---|
| `FLEETFLOW_JWT_SECRET` | HS256 signing secret, >= 32 bytes. **Change it.** |
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | PostgreSQL connection (default: H2) |
| `REDIS_HOST`, `REDIS_PORT`, `REDIS_PASSWORD` | Redis connection used for rate limiting; `docker compose` requires `REDIS_PASSWORD` |
| `FLEETFLOW_RATE_LIMIT_FALLBACK_ENABLED` | keep rate limiting with an in-memory store while Redis is down (default `true`; `false` fails closed with 503) |
| `PLATFORM_ADMIN_EMAIL`, `PLATFORM_ADMIN_PASSWORD` | seeds the platform administrator |

Health: `GET /actuator/health`.

## Quick tour (the doc-03 end-to-end scenario)

```bash
H='Content-Type: application/json'
# 1. register a company -> returns accessToken scoped to the new tenant
curl -s -X POST localhost:8080/api/v1/auth/register-company -H "$H" -d '{
  "companyName":"Alpha Logistics","contactEmail":"ops@alpha.test","ownerName":"Sara","ownerEmail":"sara@alpha.test","password":"a-long-password-1"}'
TOKEN=...   # copy accessToken
A="Authorization: Bearer $TOKEN"
# 2. invite staff (returns a one-time token; accept it with POST /api/v1/invitations/accept)
curl -s -X POST localhost:8080/api/v1/invitations -H "$H" -H "$A" -d '{"email":"dispatch@alpha.test","role":"DISPATCHER"}'
# 3. fleet, customer, shipment, assignment
curl -s -X POST localhost:8080/api/v1/vehicles  -H "$H" -H "$A" -d '{"registrationNumber":"AB-123","make":"Volvo","model":"FH","type":"TRUCK","capacityKg":5000}'
curl -s -X POST localhost:8080/api/v1/drivers   -H "$H" -H "$A" -d '{"firstName":"Ahmed","lastName":"B","licenseNumber":"LIC-1","licenseExpiry":"2099-01-01"}'
curl -s -X POST localhost:8080/api/v1/customers -H "$H" -H "$A" -d '{"name":"Acme"}'
# ... see FleetFlowEndToEndTest for the full request bodies
```

## API summary (`/api/v1`)

| Area | Endpoints |
|---|---|
| Auth | `POST /auth/register-company`, `/auth/login`, `/auth/select-tenant`, `/auth/logout` · `GET /me`, `/me/memberships` |
| Company | `GET/PUT /tenant` · `GET /memberships`, `PATCH /memberships/{id}` · `POST/GET /invitations`, `DELETE /invitations/{id}`, `POST /invitations/accept`, `/invitations/decline` |
| Fleet | `POST/GET /vehicles`, `GET/PATCH /vehicles/{id}` · `POST/GET /drivers`, `GET/PATCH /drivers/{id}` |
| Customers | `POST/GET /customers`, `GET/PATCH /customers/{id}`, `POST /customers/{id}/archive` |
| Shipments | `POST/GET /shipments`, `GET/PATCH /shipments/{id}`, `POST /shipments/{id}/submit|hold|release|cancel` |
| Dispatch | `POST/GET /assignments`, `GET /assignments/{id}`, `GET /assignments/my`, `POST /assignments/{id}/cancel|reassign|accept`, `GET /dispatch/eligible` |
| Tracking | `POST /shipments/{id}/status-updates`, `POST /shipments/{id}/locations`, `GET /shipments/{id}/tracking` |
| Billing | `POST/GET /invoices`, `GET /invoices/{id}`, `PATCH /invoices/{id}/payment-status`, `GET /export/invoices/{id}?format=PDF\|CSV` |
| Other | `GET /notifications`, `POST /notifications/{id}/read` · `GET /analytics/shipments|fleet-utilization|delivery-performance` · `GET /audit` |
| Platform | `GET /platform/tenants`, `POST /platform/tenants/{id}/suspend|reactivate` |

Errors use one shape: `{code, message, correlationId, timestamp, details[]}` with codes such as `VALIDATION_FAILED`, `RESOURCE_NOT_FOUND`,
`ACCESS_DENIED`, `CONFLICT`, `BUSINESS_RULE_VIOLATION`, `TENANT_CONTEXT_REQUIRED`. Lists are paged: `?page=0&size=20` (max 100).

## Tenant isolation (the core guarantee)

* The tenant id comes **only** from the signed JWT (`CurrentUser`), never from a body, path or query parameter.
* Every repository lookup is `…AndTenantId(…)`; a resource of another tenant is indistinguishable from a missing one (404).
* `TenantAccessFilter` re-checks on **every request** that the tenant is ACTIVE, the membership is ACTIVE and the role still matches,
  so suspension and role changes take effect immediately.
* Database: every tenant-owned table has `tenant_id`; business identifiers are unique per tenant; relations use **composite
  `(tenant_id, id)` foreign keys**, so a cross-tenant relation cannot exist even through a bug.
* Platform admin tokens carry no tenant claim and cannot reach tenant endpoints; platform endpoints only expose tenant metadata.

## Roles and permissions

`COMPANY_OWNER`, `COMPANY_ADMIN` (all tenant permissions; only an owner can grant/modify the owner role), `FLEET_MANAGER`, `DISPATCHER`,
`DRIVER`, `FINANCE_MANAGER`, `CUSTOMER_USER` (sees only shipments of customers linked to their user). See `security/Role.java`.
Link a driver login to a driver record with `userId` on the driver; link a customer login with `userId` on the customer.
Accepting a DRIVER invitation creates the driver record automatically (with a placeholder `PENDING-…` licence to replace).

## Shipment lifecycle

`DRAFT → PENDING_DISPATCH → ASSIGNED → PICKED_UP → IN_TRANSIT → DELIVERED`, plus `ON_HOLD`, `CANCELLED`, `DELIVERY_FAILED`
(see `ShipmentStatus`). All changes go through `ShipmentService.applyTransition`, which validates the transition, appends status
history and publishes the event. Repeating the current status from the driver app is a safe no-op.

## Dispatch concurrency

`assign` locks shipment → driver → vehicle rows (`PESSIMISTIC_WRITE`, fixed order) and then checks availability, licence validity,
capacity and overlapping active assignments, so two dispatchers cannot double-book. An identical retry returns the existing assignment.

## Deliberately out of the MVP (post-MVP in the spec, or needs a product decision)

Kafka/outbox and separate deployables · refresh tokens and token revocation · email delivery (invitation tokens are returned in the
API response) and email verification · rate limiting · CORS configuration · PostgreSQL Row-Level Security (the schema is ready for it)
· partial unique index "one active assignment per shipment" (enforced today by row locks) · idempotency-key header for shipment
creation · maintenance records, customer address book, proof of delivery, live GPS maps, route optimisation · Redis.
Known gap: a driver or vehicle moved to inactive/maintenance does not automatically cancel its already-planned assignments.
