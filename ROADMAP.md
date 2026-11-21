# FleetFlow roadmap and gap tracker

Last updated: 2026-11-22. Tick a box when the work is merged and tested.
Requirement IDs (FR-xxx) come from `02-functional-requirements.md`; priorities are the spec's: **Must / Should / Could**.

## 1. Where we are

| Measure | Status |
|---|---|
| Functional requirements fully implemented | 60 of 70 (about 86%) |
| **Must** requirements fully met | 44 of 45 (about 98%); only FR-CUS-02 remains |
| Manual API checks | 49/49 (main flows), 18/18 (password reset); sessions script: run `fleetflow-test-sessions.ps1` |
| Architecture | Modular monolith (Spring Boot 4.1.2, Java 25); microservices, Kafka, Redis deliberately not built yet |

### Done since the first baseline
- [x] FR-IAM-02 Password recovery (forgot/reset, one-time hashed tokens, 60 s cooldown, no account enumeration)
- [x] A reset signs out all earlier sessions (`password_changed_at` + `TenantAccessFilter`)
- [x] Fix: `location_observations.accuracy_m` column mapping (tracking endpoints returned 500)
- [x] **FR-IAM-01 Sign out**: server-side sessions, 15-minute access tokens, single-use rotating refresh tokens, reuse (theft) detection, `/auth/refresh`, `/auth/logout`, `/auth/logout-all`; a password reset also ends every session

## 2. Specification gaps

### Must
- [ ] **FR-CUS-02 Contact persons**: a customer has one contact name; the spec wants several contact persons.

### Should
- [ ] FR-CUS-03 Multiple pickup/delivery addresses per customer (and shipments choosing from them)
- [ ] FR-FLT-08 Assignment history per driver and per vehicle *(partly done: assignments can be listed)*
- [ ] FR-NTF-04 Notification delivery attempts, failure records, safe retry
- [ ] UC-01 alternative flow: email verification before the workspace becomes active

### Could
- [ ] FR-FLT-09 Maintenance records and reminders (and blocking assignment during maintenance)
- [ ] FR-SHP-08 Proof of delivery (photo/signature upload, geotag)
- [ ] FR-NTF-03 Notification preferences
- [ ] FR-BIL-05 Invoice export (PDF/CSV)
- [ ] FR-TRK-07 Live GPS stream and map view *(partly done: locations are stored and the latest one is returned)*
- [ ] FR-ANL-05 Analytics read models built from events

## 3. Backend hardening (before real users)

### Security
- [x] Refresh tokens + shorter access token (15 min)
- [ ] Refresh token transport for the web app: consider an HttpOnly cookie scoped to `/api/v1/auth/refresh` (currently returned in the JSON body)
- [ ] Rate limiting per IP on login, refresh, forgot-password, reset-password, invitation accept
- [ ] Account lockout / throttling after repeated failed logins
- [ ] Change-password endpoint for signed-in users
- [ ] Real mail provider behind `MailService` (the dev `LoggingMailService` writes links to the log) and invitation emails (tokens are currently returned in the API response)
- [ ] CORS configuration, security headers, secrets from environment/secret manager
- [ ] MFA for owners/admins and platform admin
- [ ] PostgreSQL Row-Level Security as defence in depth
- [ ] Dependency vulnerability scanning in CI
- [ ] Cache or reduce the 4 database lookups per request done by `TenantAccessFilter` (session, user, tenant, membership)
- [ ] Session list endpoint ("your devices") and revoking a single other session

### Reliability and data
- [ ] Run everything against PostgreSQL (H2 is forgiving); add Testcontainers
- [ ] Idempotency-Key header for shipment and invoice creation
- [ ] Partial unique index "one active assignment per shipment" (PostgreSQL)
- [ ] Known gap: making a driver/vehicle inactive or in maintenance does not cancel its already planned assignments
- [ ] Retention/deletion of location history; tenant export and offboarding
- [ ] Backups and a tested restore

### Operations
- [ ] OpenAPI/Swagger documentation
- [ ] Metrics (Prometheus), tracing (OpenTelemetry), JSON logs, alerts
- [ ] CI/CD pipeline, environments, HTTPS deployment
- [ ] Load tests and benchmarks following `10-performance-strategy.md`

## 4. Test coverage still missing
- [ ] Driver role: `/assignments/my`, accept, status updates restricted to the assigned driver
- [ ] Customer-user role: sees only its own shipments and tracking
- [ ] Reassign and cancel an assignment; hold / release / cancel a shipment (including cancel while assigned)
- [ ] Platform admin: suspend and reactivate a tenant (users blocked immediately)
- [ ] Invitation edge cases: expired, revoked, declined, existing user accepting
- [ ] Concurrency: two dispatchers assigning the same driver/vehicle at the same time
- [ ] Cross-tenant attempt on **every** endpoint (automated)
- [ ] Convert the PowerShell scenarios into JUnit tests that run in CI
- [ ] Concurrent refresh with the same token (two tabs) under real load

## 5. Beyond the backend (a complete platform)
- [ ] Staff web app, starting with the dispatch board
- [ ] Driver app (responsive web first; native/cross-platform for background GPS and offline queue)
- [ ] Customer tracking portal (limited public API)
- [ ] Maps: provider, geocoding, live positions, route display, ETA
- [ ] Platform administration console (UI for the existing platform endpoints)
- [ ] SaaS business side: plans, usage limits, payments, terms/privacy, GDPR-style export and deletion
- [ ] Architecture evolution when justified: Kafka + outbox, microservices, Redis, Kubernetes

## 6. Suggested order
1. Run `mvn test`, run the PowerShell scripts, commit and push.
2. **Test the untested paths** (section 4) and run on PostgreSQL with Testcontainers.
3. **Customer contact persons** (FR-CUS-02, the last Must) and addresses (FR-CUS-03); assignment history (FR-FLT-08).
4. Real email delivery, rate limiting, OpenAPI docs.
5. Start the staff web app (dispatch board).
