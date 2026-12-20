# AGENTS.md — fleetflow-web

## Snapshot

SvelteKit 3 + Svelte 5 + TypeScript front end for FleetFlow. Two surfaces: an SSR marketing site and a client-rendered,
role-aware operations workspace over the real Spring Boot API. Dev server port **3000**. The legacy `fleetflow-ui` app
also defaults to 3000; run only one at a time.

Source of truth for commands and routes: `README.md`; for API shapes and roles: `src/lib/contract.ts`.

## Commands

```sh
npm install
npm run dev       # 3000, proxies /api /actuator /oauth2 /login/oauth2 to localhost:8080
npm run check     # must stay at 0 errors, 0 warnings
npm run build
npm run preview
npm run lint
```

Backend for OAuth and email links: run it on 8080 with `APP_FRONTEND_URL=http://localhost:3000`.

## Non-obvious rules

- Import app code with `#lib/...` (subpath import via `package.json` `"imports"` + tsconfig `paths`). `$lib` is removed
  in SvelteKit 3 and fails at build time even if `svelte-check` passes.
- `$app/environment` is gone; use `$app/env` for `dev`, `browser`, `building`, `version`.
- `goto` options are `replace`, `reset`, `invalidateAll`, `state`, `noScroll`, `keepFocus`. `replaceState` is deprecated.
- Routes:
  - `(marketing)` is the SEO/SSR surface (canonical links, JSON-LD, indexable).
  - `(auth)`, `(app)/app`, `(platform)/platform` set `ssr = false` and `noindex`; guards run in `+layout.svelte` on mount.
  - `(marketing)/design` and `dev/inspector` must 404 in production. Marketing routes guard via a universal load; the
    inspector is client-rendered so it guards in `+page.server.ts`.
- Fetch through `api.ts` only. It handles the bearer header, one shared refresh on 401 with a single replay,
  `Retry-After`, the `{code,message,correlationId,timestamp,details[]}` error shape, and the in-memory call log used by
  `/dev/inspector`. Network failures must not clear the session — only 401/403 from `/me` or refresh.
- Tokens live in `sessionStorage` (`tokens.ts`). Do not add cookies or localStorage persistence without a decision
  covering the security model.
- Tenant context comes from the token; never send a tenant id from the UI. Cross-tenant data must look like a 404.
- `contract.ts` owns enums, role labels, permission maps and lifecycle labels/tones. Never hard-code status strings,
  role names or transition lists in pages.
- Lists are paged (`PageResponse`, max size 100) with no server search/sort. `/app/search` fans out over list endpoints
  (latest 100 per domain) and filters client-side; keep that limitation visible in copy.
- Query state is TanStack Query v6 (`createQuery(() => ({...}))`, `createMutation`). Use `queries.ts` keys and
  invalidation; do not introduce a second data library.
- UI primitives live in `src/lib/components/ui` (shadcn-svelte style, bits-ui + Tailwind). Use them instead of raw
  `<button>`/`<input>` so tones, focus rings and density stay consistent. Colors: navy/blue/white with semantic tones.
- Marketing copy must describe shipped behaviour. Do not present roadmap items as features, and keep the admitted gaps
  (no email delivery, no global search, client-side list filtering) explicit.

## Role model (UI gating)

`COMPANY_OWNER`/`COMPANY_ADMIN` full; `FLEET_MANAGER` fleet write + operations read; `DISPATCHER` shipments/assignments/
customers write + fleet read; `FINANCE_MANAGER` invoices; `DRIVER` only `/app/my-work`; `CUSTOMER_USER` shipment read.
The API is authoritative; the UI only hides what would fail.

## Gotchas

- `session.init()` must stay idempotent (`ready` flag) and is awaited by every guarded layout.
- Drivers cannot call `/shipments`; use `/assignments/my` and the my-work surface.
- Invoices exist only for `DELIVERED` shipments and only once; partial payment must be `0 < amount < total`.
- A driver login only sees `/app/my-work` once its membership is linked to a driver record (`userId` on the driver).
  Accepting a DRIVER invitation does this automatically (fleet provisions the driver with a placeholder
  `PENDING-…` licence that must be replaced); owners/admins can also link or unlink it from Fleet → Drivers →
  Linked login.
- Windows PowerShell renders some UTF-8 punctuation as mojibake; verify files with Node before "fixing" text.
