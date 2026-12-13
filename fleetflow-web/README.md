# FleetFlow Web

The FleetFlow front end: a marketing site and a role-aware operations workspace for the FleetFlow API. Built with
SvelteKit, Svelte 5 and TypeScript, with a local shadcn-style component layer on Tailwind CSS.

Everything on screen comes from the real backend. There is no seeded demo data, no synthetic charts and no decorative
map. Empty workspaces say so and point at the next useful action.

## Requirements

- Node 24+
- The FleetFlow backend running on `http://localhost:8080` (see `../README.md`)

## Run it

```sh
npm install
npm run dev     # http://localhost:3000
```

The dev server proxies `/api`, `/actuator`, `/oauth2` and `/login/oauth2` to `http://localhost:8080` (override the
target with `BACKEND_URL`). The older `fleetflow-ui` app also defaults to port 3000; run one at a time. That app is
left untouched.

Start the backend so OAuth redirects come back to this app:

```sh
cd ..
APP_FRONTEND_URL=http://localhost:3000 mvn spring-boot:run
```

`APP_FRONTEND_URL` sets `fleetflow.app.frontend-url`, which is where the backend sends Google sign-in callbacks and
builds verification, reset and invitation links.

Useful commands:

```sh
npm run check   # svelte-check, 0 errors / 0 warnings is the bar
npm run build   # production build
npm run preview # serve the production build on 3000
npm run lint    # prettier + eslint
npm run format  # prettier
```

## Routes

| Area | Path | Notes |
| --- | --- | --- |
| Marketing | `/`, `/features`, `/security`, `/pricing`, `/about`, `/contact`, `/legal/terms`, `/legal/privacy` | Server-rendered, indexable, canonical + JSON-LD per page |
| Auth | `/login`, `/register`, `/forgot-password`, `/reset-password`, `/verify-email`, `/accept-invitation`, `/select-workspace`, `/oauth/callback`, `/oauth/register-company` | Client-rendered, `noindex` |
| Workspace | `/app/dashboard`, `/app/shipments`, `/app/dispatch`, `/app/fleet/vehicles`, `/app/fleet/drivers`, `/app/customers`, `/app/billing`, `/app/team`, `/app/inbox`, `/app/settings`, `/app/audit`, `/app/search`, `/app/my-work` | Guarded by session + tenant |
| Platform | `/platform/tenants` | Platform-admin only, tenant metadata only |
| Dev only | `/design`, `/dev/inspector` | 404 in production builds |

`/legal` redirects to `/legal/terms`, `/app` to `/app/dashboard`, `/platform` to `/platform/tenants`.

## Architecture

```
src/
  lib/
    contract.ts        API types, enums, roles, permissions, nav, lifecycle labels/tones
    api.ts             fetch wrapper: bearer auth, single-flight refresh, error shape, call log
    tokens.ts          sessionStorage persistence for the session payload
    session.svelte.ts  reactive session store used by guards and the shell
    queries.ts         TanStack Query client, query keys, invalidation helpers
    data.ts            one typed function per backend endpoint
    auth.ts            redirect/`next` handling and post-login destinations
    components/
      ui/              shadcn-style primitives (button, input, table, modal, …)
      app/             shell: sidebar, topbar, loaders
      marketing/       header/footer
  routes/
    (marketing)/       public, SSR, SEO surface
    (auth)/            sign-in and account flows
    (app)/app/         operations workspace
    (platform)/        platform console
    dev/inspector/     request inspector (development only)
```

Rules of thumb:

- `contract.ts` is the single source of truth for API shapes, role labels, permissions and allowed transitions. Do not
  hard-code a status string in a page; use the exported maps.
- Imports inside the app use the `#lib` subpath alias, not `$lib`.
- Tenant identity comes from the signed token. The UI never sends a tenant id in a body, path or query.
- Marketing pages are the only SSR surface. Auth, workspace and platform routes set `ssr = false` and `noindex`
  because they depend on browser storage.
- Lists use `PageResponse` (`?page=&size=`, max 100). There is no server-side search or sort; `/app/search` fans out
  across list endpoints and filters client-side.
- Mutations invalidate the queries they affect through `queries.ts`; do not refetch whole screens manually.
- Use the primitives in `components/ui` rather than raw markup so focus states, tones and density stay consistent.

## Authentication and sessions

- Access and refresh tokens live in `sessionStorage` for the signed-in tab. Nothing is written to a long-lived cookie
  by the front end.
- A single 401 triggers one shared refresh call; the original request is replayed once. Refresh tokens rotate on every
  use, and reuse is rejected by the server.
- A failed refresh (401/403) clears the session and redirects to `/login?expired=1`. A network failure does **not**
  clear the session; the workspace shows an error state instead.
- Google sign-in links to `/oauth2/authorization/google?intent=login|register` through the proxy. The backend redirects
  back to `frontend-url` (`/oauth/callback`, or `/oauth/register-company` for a new Google account).
- Invitation responses carry the raw token once; the UI builds `/accept-invitation?token=…`. This build does not send
  invitation email.

## Roles

`COMPANY_OWNER` and `COMPANY_ADMIN` see everything. `FLEET_MANAGER` manages fleet and reads operations.
`DISPATCHER` manages shipments, dispatch and customers. `FINANCE_MANAGER` manages invoices and reads shipments and
customers. `DRIVER` only sees `/app/my-work` (assignments and status reporting). `CUSTOMER_USER` can read shipments.
Navigation and actions are filtered by `PERMISSIONS` in `contract.ts`; the server remains the authority.

## Design system

- Palette: navy ink, blue primary action, white surfaces, semantic success/warning/danger tones. Tokens and base
  classes live in `src/routes/layout.css`.
- Type: Inter (variable), tabular numerals for money and counts, monospace for references and ids.
- `/design` renders the palette, type scale, controls, status pills, tables, timelines and states. It is development
  only.
- `/dev/inspector` records every API request (method, path, status, latency, error code, correlation id) and the
  current session summary without exposing tokens.

## Known gaps

- There is no email delivery for invitations, verification or password reset in this build; tokens are returned by the
  API and surfaced by the UI.
- No backend CORS or global search endpoint; the dev proxy and the client-side search fan-out cover development.
- Filtering and sorting on list screens is client-side within the loaded page.
