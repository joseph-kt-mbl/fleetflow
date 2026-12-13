import { useEffect, useState, useSyncExternalStore } from "react";
import { ApiError, api, claims, getCalls, getLogin, refreshSession, signOutEverywhere, subscribe } from "../api.js";
import { Badge, ErrorBox, Field, Json, Panel, useAction } from "../ui.jsx";

function Session() {
  const login = useSyncExternalStore(subscribe, getLogin);
  const [now, setNow] = useState(Date.now());
  const [run, st] = useAction();
  useEffect(() => { const t = setInterval(() => setNow(Date.now()), 1000); return () => clearInterval(t); }, []);
  const c = login && claims(login.accessToken);
  const left = c ? Math.round(c.exp - now / 1000) : 0;
  return (
    <Panel title="Session" actions={
      <>
        <button className="ghost small" onClick={() => run(async () => { await refreshSession(); })}>Refresh now (rotates the refresh token)</button>
        <button className="danger small" onClick={signOutEverywhere}>Sign out everywhere</button>
      </>}>
      <ErrorBox error={st.error} />
      {c ? <>
        <p>Access token expires in <strong>{left > 0 ? `${Math.floor(left / 60)} min ${left % 60} s` : "0 s (the next call refreshes it)"}</strong>. The app refreshes it automatically once on a 401.</p>
        <h3>Access token claims</h3>
        <Json value={{ ...c, exp: `${c.exp} (${new Date(c.exp * 1000).toLocaleTimeString()})`, iat: `${c.iat} (${new Date(c.iat * 1000).toLocaleTimeString()})` }} />
        <p className="muted"><strong>sid</strong> is the server-side session: logging out or resetting the password revokes it and kills this token at once. Refresh token (single use, rotates): <span className="mono">{login.refreshToken.slice(0, 10)}...</span></p>
      </> : <p className="muted">Not signed in.</p>}
    </Panel>
  );
}

function Log() {
  const calls = useSyncExternalStore(subscribe, getCalls);
  const [sel, setSel] = useState(null);
  const shown = calls.find((c) => c.id === sel) || calls[0];
  const tone = (s) => (s >= 200 && s < 300 ? "ok" : s >= 500 || s === 0 ? "bad" : "warn");
  return (
    <Panel title="API call log (this browser tab, latest 100)">
      <div className="grid cols-2">
        <div style={{ maxHeight: 360, overflow: "auto" }}>
          {calls.length === 0 && <p className="muted">No call yet.</p>}
          {calls.map((c) => (
            <div key={c.id} className="row mono" style={{ cursor: "pointer", padding: "2px 0", background: shown && shown.id === c.id ? "#f5f5f5" : "" }} onClick={() => setSel(c.id)}>
              <Badge tone={tone(c.status)}>{c.status}</Badge><span>{c.method}</span><span className="grow">{c.path}</span><span className="muted">{c.ms} ms</span>
            </div>
          ))}
        </div>
        {shown && <div>
          <p className="mono">{shown.method} {shown.path} {shown.authed ? "(with bearer token)" : "(no token)"}{shown.retryAfter ? ` · retry-after ${shown.retryAfter}s` : ""}</p>
          <h3>Request</h3><Json value={shown.request === undefined ? "(no body)" : shown.request} />
          <h3>Response</h3><Json value={shown.response === null ? "(empty)" : shown.response} />
        </div>}
      </div>
    </Panel>
  );
}

function Console() {
  const [method, setMethod] = useState("GET");
  const [path, setPath] = useState("/vehicles?size=5");
  const [body, setBody] = useState("");
  const [out, setOut] = useState(null);
  const [run, st] = useAction();
  const send = () => run(async () => {
    let parsed;
    if (body.trim()) { try { parsed = JSON.parse(body); } catch { throw new ApiError(0, { code: "BAD_JSON", message: "The body is not valid JSON" }); } }
    else if (method !== "GET" && method !== "DELETE") parsed = {};
    setOut(await api(method, path, parsed));
  });
  return (
    <Panel title="Raw request (everything under /api/v1)">
      <div className="row">
        <select value={method} onChange={(e) => setMethod(e.target.value)}>{["GET", "POST", "PATCH", "PUT", "DELETE"].map((m) => <option key={m}>{m}</option>)}</select>
        <input className="grow mono" value={path} onChange={(e) => setPath(e.target.value)} />
        <button onClick={send} disabled={st.busy}>Send</button>
      </div>
      <Field label="JSON body (optional)"><textarea value={body} onChange={(e) => setBody(e.target.value)} placeholder='{"name": "Acme"}' /></Field>
      <ErrorBox error={st.error} />
      {out !== null && <Json value={out === undefined ? "(empty)" : out} />}
    </Panel>
  );
}

export default function Inspector() {
  return <div className="grid"><Session /><Log /><Console /></div>;
}
