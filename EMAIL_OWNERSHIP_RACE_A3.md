# A3 — Email ownership race (concurrent identity writes)

## Rule (invariant)

One normalized email may belong to **at most one FleetFlow user** across:

- `app_users.email` (primary sign-in email), and
- `oauth_accounts.provider_email` (verified Google/provider email).

The same user may own the same email in both places. A different user must be rejected.

This is the only intended same-email case: a user registered with a Gmail/password and later links the same Google account, so the same email appears as primary email and provider email for the same `app_users.id`.

## Problem

The sequential check was already implemented (`EmailOwnershipGuard` + unique index on `oauth_accounts.provider_email` from V5), so normal one-at-a-time collisions were blocked. The remaining gap was a **cross-table race**.

`EmailOwnershipGuard.assertEmailAvailable(...)` was check-then-act:

1. read `app_users` for the email
2. read `oauth_accounts` for the email
3. caller inserts later

The DB had two separate unique indexes (one per table), but no single constraint that says “this email can exist in both tables only for the same user”. Under default `READ COMMITTED`, two concurrent transactions could both pass both reads before either committed:

```text
T1: register user A with X              T2: link Google X to user B
-------------------------               ----------------------------
BEGIN                                   BEGIN
SELECT app_users(X) -> none
                                        SELECT app_users(X) -> none
SELECT oauth_accounts(X) -> none
                                        SELECT oauth_accounts(X) -> none
INSERT app_users(X -> A)                INSERT oauth_accounts(X -> B)
COMMIT                                  COMMIT

Result: X is owned by A (primary) and B (OAuth)  => invariant broken
```

Impact: data inconsistency and blocked/confused Google login (`email_conflict`) for the affected account. Not a silent takeover, but the invariant could be violated again.

## Options considered

### Option 1 — PostgreSQL advisory transaction lock (chosen)

Serialize identity writes by normalized email.

```text
T1                                      T2
--                                      --
BEGIN                                   BEGIN
pg_advisory_xact_lock(hash(email))      pg_advisory_xact_lock(hash(email))  [waits]
check + insert (A owns X)
COMMIT  (lock released)                 lock acquired
                                        re-check sees A owns X -> reject
                                        ROLLBACK
```

- **Pros:** smallest change, no migration, no new table, lock is per-email (unrelated emails do not block), released automatically on commit/rollback.
- **Cons:** PostgreSQL-specific (`pg_advisory_xact_lock` / `hashtextextended`). H2 dev fallback has no cross-process DB lock; the real deployment target is PostgreSQL and the concurrency test runs on PostgreSQL Testcontainers.

### Option 2 — `email_claims` table

Add one row per normalized email with a DB key as the single owner gate.

```text
email_claims(email PK, user_id)

T1: INSERT (X, A) -> OK                 T2: INSERT (X, B) -> PK conflict/wait then reject
```

- **Pros:** invariant enforced by one DB key, works the same on H2/Postgres.
- **Cons:** needs V6 migration + backfill + conflict handling for dirty data, more code, every writer must insert/claim.

## What was implemented (Option 1)

- Added write-path guard method `assertEmailAvailableForWrite(email, ownerUserId)`:
  - normalizes email
  - takes a PostgreSQL transaction-scoped advisory lock keyed by the normalized email (`pg_advisory_xact_lock(hashtextextended(:email, 0))`)
  - then runs the existing cross-table owner check
- Kept `assertEmailAvailable(email, ownerUserId)` for read-only/login checks (no lock).
- Postgres detection is done once via JDBC metadata (`Session.doWork`); non-Postgres falls back safely (no advisory lock).
- Switched identity write call sites to the write-path guard:
  - password registration
  - Google registration
  - invitation acceptance (new-user branch)
  - OAuth verified-subject linking
  - platform admin seeding (seeder made `@Transactional` so the lock is transaction-scoped)

The rule is unchanged: same owner passes, different owner gets `OAuthEmailConflict`.

## Tests

Added `EmailOwnershipConcurrencyTest` (Spring Boot + PostgreSQL Testcontainers):

- races a primary-email registration write path against a Google link write path for the same normalized email
- asserts both cannot succeed
- asserts the email is never owned by two different users
- asserts same-user case remains valid (primary + OAuth email owned by one user)

Verified:

- `mvn -Dtest=OAuthEmailOwnershipTest,EmailOwnershipConcurrencyTest test` -> PASS (5 tests, 0 failures/errors)
- Full `mvn verify` was started as the final confirmation (with a valid `FLEETFLOW_JWT_SECRET` set in the shell because unrelated JWT-issuing tests require a >=256-bit secret). Commit/push should happen only after it passes.
