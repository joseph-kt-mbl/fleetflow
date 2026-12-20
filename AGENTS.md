# AGENTS.md

## Project snapshot
- FleetFlow is a modular-monolith logistics/fleet SaaS (Spring Boot 4.1.2, Java 25, Spring Security 7/JWT, JPA/Hibernate, Flyway, PostgreSQL). Source of truth: `pom.xml`, `README.md`, `ROADMAP.md`.
- Backend: single Maven module at repo root (`src/main/java/com/fleetflow`, entry `FleetFlowApplication`). Frontend: separate Vite/React app in `fleetflow-ui/` (no backend CORS by default; dev server proxies API).
- No `mvnw`/Makefile in repo; use system `mvn`/`npm`.

## Commands (verified)
- Backend run (H2, zero setup): `mvn spring-boot:run`
- Backend tests/build: `mvn verify` (runs JUnit tests + packages). Focused test: `mvn -Dtest=FleetFlowEndToEndTest test` (or any test class name).
- Full stack (Postgres + app + pgadmin): `docker compose up --build` (see `docker-compose.yml`; requires env vars such as `POSTGRES_*`, `REDIS_PASSWORD`, `FLEETFLOW_JWT_SECRET`, `PLATFORM_ADMIN_*`, Google OAuth creds).
- Frontend (`fleetflow-ui/`): `npm install`; `npm run dev` (http://localhost:3000, proxies `/api` and `/actuator` to `http://localhost:8080`, override with `BACKEND_URL=...`); `npm run build`.

## Architecture / boundaries (matters for changes)
- Domain packages under `com.fleetflow`: `identity`/`security`/`platform` (auth, tenants, users, memberships, invitations, JWT), `fleet`, `customer`, `shipment`, `dispatch`, `tracking`, `billing`, `notification`, `analytics`, plus `common` (errors/audit/paging/sequence) and `audit`. Keep module ownership aligned with these packages (see `README.md` table).
- Cross-module coordination uses service calls and Spring application events published in-transaction (e.g. `ShipmentStatusChanged`, `AssignmentCreated/Cancelled`) — preserve these seams; do not couple modules in ways that break future extraction.
- API is under `/api/v1` (`*Controller` classes per domain). Errors use one shape `{code,message,correlationId,timestamp,details[]}` via `common/GlobalExceptionHandler` and `common/Errors.*`; lists are paged (`PageResponse`, `?page=0&size=20`, max 100).

## Non-obvious backend rules
- Tenant isolation is the core invariant: tenant comes only from the signed JWT (`security/CurrentUser`), never request body/path/query. Repo lookups are tenant-scoped (`...AndTenantId(...)`); cross-tenant access must look like not-found (404). `TenantAccessFilter` re-checks session/user/tenant/membership on every request (suspension/role change takes effect immediately). DB uses `tenant_id` + composite `(tenant_id,id)` FKs (Flyway `V1__init.sql`).
- Platform-admin tokens carry no tenant claim and must not reach tenant endpoints; platform endpoints expose tenant metadata only (`platform/`, `SecurityConfig`).
- Shipment lifecycle changes go only through `ShipmentService.applyTransition` (validates transition, writes status history, publishes event). Repeating the current driver status is treated as a safe no-op. See `shipment/ShipmentStatus`.
- Dispatch assignment locks rows in fixed order shipment -> driver -> vehicle (`PESSIMISTIC_WRITE`) and enforces availability/licence/capacity/overlap; identical retry returns existing assignment (`dispatch/DispatchService`).
- Schema is Flyway-owned (`spring.jpa.hibernate.ddl-auto=none`, migrations in `src/main/resources/db/migration` V1-V3). Do not rely on Hibernate DDL.
- Rate limiting uses Redis, but falls back to an in-memory fixed-window store when Redis is unavailable (best effort, per instance; breaker opens after 3 failures for 30s). Set `FLEETFLOW_RATE_LIMIT_FALLBACK_ENABLED=false` to fail closed with 503 instead. Invalid keys never fall back. See `common/RateLimitConfiguration`. 

## Config / runtime quirks
- Default profile runs on in-memory H2 (PostgreSQL mode) with zero setup. `application-docker.yml` / `application-local.yml` configure Postgres; docker compose sets `SPRING_PROFILES_ACTIVE=docker`.
- Real deployments must override `FLEETFLOW_JWT_SECRET` (>=32 bytes). Platform admin is seeded from `PLATFORM_ADMIN_EMAIL/PASSWORD`. Google OAuth client id/secret are required by config.
- Email verification/invitation/reset link templates default to `http://localhost:3000/...` (matches Vite dev port). Dev flows may expose invitation/reset tokens (see `fleetflow.invitations.expose-token`, UI README notes).

## Tests
- Tests are Spring Boot integration-style (`@SpringBootTest`, random port) under `src/test/java/com/fleetflow`. `FleetFlowEndToEndTest` is the main end-to-end scenario (also asserts tenant isolation) and uses Testcontainers PostgreSQL (`postgres:17`) with `@ActiveProfiles("local")` + dynamic datasource props — Docker must be available to run it.
- Other focused tests cover sessions/refresh, password reset, email verification, concurrency, assignment history, customer details. Prefer adding/adjusting tests alongside the domain service/controller you change.

## Existing docs / gotchas
- Read `README.md` for the API tour and security model; `ROADMAP.md` for known gaps/status (e.g. driver/vehicle inactivation does not auto-cancel planned assignments; refresh token is JSON body, not cookie; no backend CORS/rate-limit yet). Do not re-document speculative roadmap items as implemented behavior.
- `fleetflow-ui/README.md` documents the dev proxy, page-to-feature mapping, and the CORS snippet needed only when serving UI/API on different origins.
