import { useEffect, useState } from "react";

export function Panel({ title, actions, children, className = "" }) {
  return (
    <section className={`panel ${className}`}>
      {(title || actions) && (
        <header className="panel-head">
          <h2>{title}</h2>
          <div className="row">{actions}</div>
        </header>
      )}
      {children}
    </section>
  );
}

export function Field({ label, hint, children }) {
  return (
    <label className="field">
      <span>{label}</span>
      {children}
      {hint && <small>{hint}</small>}
    </label>
  );
}

export const Badge = ({ children, tone }) => <span className={`badge ${tone || ""}`}>{children}</span>;

export function Notice({ children, tone = "info" }) {
  return children ? <div className={`notice ${tone}`}>{children}</div> : null;
}

export function ErrorBox({ error }) {
  if (!error) return null;
  const d = error.data || {};
  const rateLimited = error.status === 429 || d.code === "RATE_LIMIT_EXCEEDED";
  const unavailable = d.code === "RATE_LIMIT_UNAVAILABLE";
  return (
    <div className="notice bad">
      <strong>{error.status ? `${error.status} ` : ""}{d.code || "ERROR"}</strong> {d.message || error.message}
      {rateLimited && <div className="muted">
        {error.retryAfter > 0
          ? `Too many attempts. Try again in ${error.retryAfter} second${error.retryAfter === 1 ? "" : "s"}.`
          : "Too many attempts. Wait a moment before trying again."}
      </div>}
      {unavailable && <div className="muted">The rate limiter is temporarily unavailable, so this request was blocked. Try again shortly.</div>}
      {Array.isArray(d.details) && d.details.length > 0 && <ul>{d.details.map((x, i) => <li key={i}>{x}</li>)}</ul>}
      {d.correlationId && <div className="muted">correlation id {d.correlationId}</div>}
    </div>
  );
}

export function Json({ value }) {
  return <pre className="json">{typeof value === "string" ? value : JSON.stringify(value, null, 2)}</pre>;
}

export function Table({ columns, rows, onRowClick, selectedId, empty = "Nothing here yet." }) {
  if (!rows || rows.length === 0) return <p className="muted">{empty}</p>;
  return (
    <div className="table-wrap">
      <table>
        <thead><tr>{columns.map((c, j) => <th key={j}>{c.label}</th>)}</tr></thead>
        <tbody>
          {rows.map((r, i) => (
            <tr key={r.id || i} className={(onRowClick ? "click " : "") + (selectedId && r.id === selectedId ? "selected" : "")}
                onClick={onRowClick ? () => onRowClick(r) : undefined}>
              {columns.map((c, j) => <td key={j}>{c.render ? c.render(r) : r[c.key]}</td>)}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

export function Tabs({ tabs, value, onChange }) {
  return (
    <nav className="tabs">
      {tabs.map(([id, label]) => (
        <button key={id} type="button" className={id === value ? "active" : ""} onClick={() => onChange(id)}>{label}</button>
      ))}
    </nav>
  );
}

export function Loading({ state }) {
  if (state.loading && !state.data) return <p className="muted">Loading...</p>;
  return <ErrorBox error={state.error} />;
}

/** Loads data on mount and whenever deps change; reload() fetches again. */
export function useLoad(fn, deps = []) {
  const [state, setState] = useState({ data: null, error: null, loading: true });
  const [n, setN] = useState(0);
  useEffect(() => {
    let alive = true;
    setState((s) => ({ ...s, loading: true }));
    Promise.resolve()
      .then(fn)
      .then((data) => alive && setState({ data, error: null, loading: false }))
      .catch((error) => alive && setState({ data: null, error, loading: false }));
    return () => { alive = false; };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [...deps, n]);
  return { ...state, reload: () => setN((x) => x + 1) };
}

/** Runs a mutation and keeps its busy/error/result state. */
export function useAction() {
  const [state, setState] = useState({ busy: false, error: null, result: null });
  const run = async (fn) => {
    setState({ busy: true, error: null, result: null });
    try {
      const result = await fn();
      setState({ busy: false, error: null, result });
      return result === undefined ? true : result;
    } catch (error) {
      setState({ busy: false, error, result: null });
      return false;
    }
  };
  return [run, state];
}

export function useForm(initial) {
  const [values, setValues] = useState(initial);
  const bind = (k) => ({ value: values[k] ?? "", onChange: (e) => setValues((v) => ({ ...v, [k]: e.target.type === "checkbox" ? e.target.checked : e.target.value })) });
  return [values, bind, setValues];
}

export const fmt = (iso) => (iso ? new Date(iso).toLocaleString() : "");
export const shortId = (id) => (id ? String(id).slice(0, 8) : "");
export const ROLES = ["COMPANY_OWNER", "COMPANY_ADMIN", "FLEET_MANAGER", "DISPATCHER", "DRIVER", "FINANCE_MANAGER", "CUSTOMER_USER"];
