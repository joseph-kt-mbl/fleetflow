# Rate limiting changes

## What was added
- `src/main/java/com/fleetflow/common/RateLimitProperties.java` (`fleetflow.rate-limit.*` config, defaults on).
- `src/main/java/com/fleetflow/common/RateLimitService.java` (in-memory fixed-window counter, per app instance; key = bucket + client IP; uses `X-Forwarded-For`/`X-Real-IP` when present).
- `src/main/java/com/fleetflow/common/RateLimitFilter.java` (Servlet filter, runs after `CorrelationIdFilter`; returns `429` with `Retry-After` and the standard error body `{code:"RATE_LIMIT_EXCEEDED", ...}`).
- `src/main/resources/application*.yml` now expose `fleetflow.rate-limit` settings (enabled, window, per-bucket max values; env-overridable).
- `src/test/java/com/fleetflow/RateLimitServiceTest.java` (unit coverage for limit/independent buckets/disabled). `src/test/resources/application.properties` disables rate limiting for the existing integration-test suite.

## Where rate limiting is applied (defensive/public endpoints)
Limited by method + exact path (per client IP, per window, default 1 minute):
- `POST /api/v1/auth/login` (credential stuffing / brute force) — `login-max` (10)
- `POST /api/v1/auth/refresh` (token abuse) — `refresh-max` (30)
- `POST /api/v1/auth/forgot-password` (reset-email spam; service also has a 60s cooldown) — `forgot-password-max` (5)
- `POST /api/v1/auth/reset-password` (token guessing / abuse) — `reset-password-max` (10)
- `POST /api/v1/auth/register-company` (mass account/workspace creation) — `register-max` (10)
- `POST /api/v1/auth/resend-verification`, `POST /api/v1/auth/verify-email` (verification abuse) — `verification-max` (10)
- `POST /api/v1/invitations/accept`, `POST /api/v1/invitations/decline` (public, token-authorised) — `invitation-max` (20)
- `POST /api/v1/auth/oauth/exchange`, `POST /api/v1/auth/oauth/register-company`, `GET /api/v1/auth/oauth/registration-details` (OAuth handoff) — `oauth-max` (20)

Not rate-limited here (authenticated / not abuse-prone in the same way): `/api/v1/auth/logout`, `/api/v1/auth/logout-all`, `/api/v1/auth/select-tenant`, and normal tenant/business endpoints (they already require auth + tenant checks).

## Notes / limits
- In-memory, per-instance: protects a single node; for multi-instance deploys back with a shared store (e.g. Redis/Bucket4j) using the same bucket keys.
- IP-based: clients behind one NAT share a bucket; `X-Forwarded-For` is trusted when present (set/overwrite it at the proxy).
- Does not replace existing defenses (bcrypt, refresh-token rotation/reuse detection, password-reset cooldown/no-enumeration, session revocation, tenant access checks).
- Verified: `mvn -Dtest=RateLimitServiceTest test` passes (rate limit disabled in tests to keep existing integration tests unchanged).
