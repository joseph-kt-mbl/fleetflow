import { useEffect, useState, useSyncExternalStore,useRef } from "react";
import { api,get, getCalls, getLogin, post, setLogin, signOut, subscribe } from "./api.js";
import { Badge, ErrorBox, Panel, useAction, useLoad } from "./ui.jsx";
import Auth from "./pages/Auth.jsx";
import Dashboard from "./pages/Dashboard.jsx";
import Fleet from "./pages/Fleet.jsx";
import Customers from "./pages/Customers.jsx";
import Shipments from "./pages/Shipments.jsx";
import Dispatch from "./pages/Dispatch.jsx";
import Billing from "./pages/Billing.jsx";
import Team from "./pages/Team.jsx";
import Inbox from "./pages/Inbox.jsx";
import Inspector from "./pages/Inspector.jsx";
import Platform from "./pages/Platform.jsx";

const PAGES = [
  ["dashboard", "Dashboard", Dashboard],
  ["fleet", "Fleet", Fleet],
  ["customers", "Customers", Customers],
  ["shipments", "Shipments", Shipments],
  ["dispatch", "Dispatch", Dispatch],
  ["billing", "Billing", Billing],
  ["team", "Team", Team],
  ["inbox", "Inbox", Inbox],
  ["inspector", "Inspector", Inspector],
];

function Health() {
  const [up, setUp] = useState(null);
  useEffect(() => {
    let alive = true;
    const check = () => fetch("/actuator/health").then((r) => alive && setUp(r.ok)).catch(() => alive && setUp(false));
    check();
    const t = setInterval(check, 10000);
    return () => { alive = false; clearInterval(t); };
  }, []);
  return <span title="GET /actuator/health"><span className={`dot ${up === null ? "" : up ? "up" : "down"}`} /> <span className="muted">backend {up === null ? "..." : up ? "up" : "unreachable"}</span></span>;
}

function Shell({ children, login, page, setPage }) {
  const calls = useSyncExternalStore(subscribe, getCalls);
  const me = useLoad(() => (login ? get("/me") : Promise.resolve(null)), [login && login.tenantId]);
  const last = calls[0];
  const [run, st] = useAction();
  const current = login && login.workspaces ? login.workspaces.find((w) => w.tenantId === login.tenantId) : null;
  const switchTo = (tenantId) => run(async () => { setLogin(await post("/auth/select-tenant", { tenantId })); });
  return (
    <>
      <div className="topbar">
        <span className="brand">FleetFlow</span>
        <Health />
        <span className="right row">
          {login && me.data && <span className="muted">{me.data.email}</span>}
          {login && login.workspaces && login.workspaces.length > 1 && login.tenantId && (
            <select value={login.tenantId} onChange={(e) => switchTo(e.target.value)} title="Switch workspace (starts a new session)">
              {login.workspaces.map((w) => <option key={w.tenantId} value={w.tenantId}>{w.tenantName}</option>)}
            </select>
          )}
          {login && current && login.workspaces.length === 1 && <span>{current.tenantName}</span>}
          {login && login.role && <Badge>{login.role}</Badge>}
          {login && login.platformAdmin && <Badge tone="warn">PLATFORM ADMIN</Badge>}
          {login && <button className="ghost small" onClick={signOut}>Sign out</button>}
        </span>
      </div>
      {st.error && <main><ErrorBox error={st.error} /></main>}
      {login && login.tenantId && (
        <nav className="mainnav">
          {PAGES.map(([id, label]) => <button key={id} className={page === id ? "active" : ""} onClick={() => setPage(id)}>{label}</button>)}
        </nav>
      )}
      <main>{children}</main>
      <div className="footer mono" onClick={() => login && login.tenantId && setPage("inspector")} title="Open the Inspector">
        {last ? `${last.method} ${last.path} -> ${last.status} (${last.ms} ms)` : "no API call yet"}
      </div>
    </>
  );
}

function Workspaces({ login }) {
  const [run, st] = useAction();
  const choose = (tenantId) => run(async () => { setLogin(await post("/auth/select-tenant", { tenantId })); });
  return (
    <div className="auth">
      <Panel title="Choose a workspace">
        <p className="muted">Your account belongs to several companies. Picking one starts a session scoped to that company.</p>
        <div className="stack">
          {login.workspaces.map((w) => (
            <button key={w.tenantId} className="ghost" onClick={() => choose(w.tenantId)}>{w.tenantName} <span className="muted">({w.role})</span></button>
          ))}
        </div>
        <ErrorBox error={st.error} />
      </Panel>
    </div>
  );
}
function OAuthCallback() {
  const [error, setError] = useState("");
  const started = useRef(false);
  useEffect(() => {
    if (started.current) return;
    started.current = true;
    const code = new URLSearchParams(window.location.search).get("code");

    if (!code) {
      setError("Missing Google login code.");
      return;
    }

    api("POST", "/auth/oauth/exchange", { code }, { auth: false })
        .then((response) => {
          setLogin(response);
          window.history.replaceState({}, "", "/");
        })
        .catch((err) => {
          setError(err.message || "Google sign in failed.");
        });
  }, []);

  return (
      <div className="auth">
        <Panel title="Google sign in">
          {error || "Completing Google sign in..."}
        </Panel>
      </div>
  );
}
export default function App() {
  const login = useSyncExternalStore(subscribe, getLogin);
  const [page, setPage] = useState("dashboard");
  let body;
  if (window.location.pathname === "/oauth/callback") body = <OAuthCallback />;
  else if (!login) body = <Auth />;
  else if (!login.tenantId && login.platformAdmin) body = <Platform />;
  else if (!login.tenantId) body = <Workspaces login={login} />;
  else {
    const Page = (PAGES.find((p) => p[0] === page) || PAGES[0])[2];
    body = <Page key={`${login.tenantId}-${page}`} />;
  }
  return <Shell login={login} page={page} setPage={setPage}>{body}</Shell>;
}
