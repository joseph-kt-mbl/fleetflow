# FleetFlow UI

A deliberately small React front end (React + Vite, no UI library, no router) whose job is to **make the backend visible**.
Every page maps to a backend feature, and every API call is recorded in the Inspector.

## Run it

```bash
npm install
npm run dev          # http://localhost:3000
```

The backend must be running on `http://localhost:8080` (change with `BACKEND_URL=http://host:port npm run dev`).

**No CORS configuration is needed in development.** The Vite dev server proxies `/api` and `/actuator` to the backend, so the
browser only talks to `localhost:3000` (same origin). Port 3000 is also what the default email link templates point to, so the
links written to the backend console ([DEV MAIL]) open this app directly (`/verify-email`, `/reset-password`, `/accept-invitation`).

### When you do want CORS (UI and API on different origins, or `VITE_API_BASE=https://api.example.com`)
Add a `CorsConfigurationSource` bean and enable it in the security chain:

```java
@Bean
CorsConfigurationSource corsConfigurationSource() {
    CorsConfiguration c = new CorsConfiguration();
    c.setAllowedOrigins(List.of("http://localhost:3000"));          // your real front-end origin(s)
    c.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
    c.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-Correlation-Id"));
    c.setExposedHeaders(List.of("X-Correlation-Id"));
    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/api/**", c);
    return source;
}
// in securityFilterChain(...):   http.cors(Customizer.withDefaults())   // before .csrf(...)
```

## What each page shows

| Page | Backend features you can see and try |
|---|---|
| Sign in / Register / Forgot / Reset / Verify / Accept invitation | UC-01/02/03, password reset, email verification (202 "pending" answer, `EMAIL_NOT_VERIFIED`, resend), invitations |
| Workspace chooser + switcher | several companies per user, `select-tenant` starts a new session |
| Dashboard | the three analytics endpoints, unread notifications |
| Fleet | vehicles and drivers, status rules (ASSIGNED is system-managed), assignment history per vehicle / driver |
| Customers | customers, contact persons (one primary), saved addresses (archive instead of delete) |
| Shipments | create from typed or saved addresses (snapshot, "copied from saved" badge), lifecycle buttons that follow the state machine, progress updates with coordinates, tracking history, assignments of the shipment |
| Dispatch | queue, eligible drivers/vehicles for a time window, assign / cancel / reassign, the driver's own desk (accept, report progress, history) |
| Billing | invoice only for delivered shipments, payment status |
| Team | members (role / suspend take effect at once), invitations (token shown only if the backend exposes it), company profile |
| Inbox | notifications, audit trail with paging |
| Inspector | the decoded access-token claims (`sid`, `role`, `tenant`, expiry countdown), refresh now (rotation), sign out everywhere, a log of every API call with request and response, and a raw request console |
| Platform (platform admin only) | list, suspend and reactivate companies |

Errors are shown as the backend sends them (`code`, `message`, `details`, correlation id), so a refused action teaches you
which rule fired.

## A tour that exercises the whole lifecycle

1. Register a company, sign in (if verification is on, open the link from the backend console first).
2. Fleet: add a vehicle and a driver. Customers: add a customer, a contact and two saved addresses.
3. Team: invite a DRIVER, accept it in a private window, copy its user id, link it to the driver on the Fleet page.
4. Shipments: create a shipment from the saved addresses. Dispatch: find eligible resources and assign.
5. Sign in as the driver (private window): Dispatch shows the driver's desk. Accept, then PICKED_UP, IN_TRANSIT, DELIVERED.
6. Billing: issue the invoice, mark it paid. Dashboard and Inbox update. Inspector shows every call.
7. Try to break it: assign the same driver twice in one window, cancel a delivered shipment, suspend a member and watch the
   next request fail, switch to the Inspector and click "Sign out everywhere".

## Notes and limits

* Tokens are kept in `sessionStorage` so a reload keeps you signed in. That is fine for learning. For production, keep the refresh
  token in an HttpOnly cookie scoped to `/api/v1/auth/refresh`, and keep the access token in memory.
* On a 401 the app refreshes the session once (single-flight, so two parallel calls never reuse a single-use refresh token) and retries.
* Pages show every action to every role on purpose; the backend refuses what the role may not do and the error is displayed.
* No tests are bundled; the app was built with `vite build` and clicked through with a mocked backend before delivery. Run it
  against the real backend and report anything that behaves differently.

## Layout

```
src/api.js          fetch wrapper: bearer token, one-shot refresh, call log, session store
src/ui.jsx          small shared pieces: Panel, Table, Field, ErrorBox, useLoad, useAction, useForm
src/App.jsx         shell, navigation, workspace chooser
src/pages/*.jsx     one file per page
```
