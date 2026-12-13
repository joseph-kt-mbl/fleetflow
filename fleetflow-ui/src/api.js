// All backend access goes through this file: one fetch wrapper that
//  - adds the bearer token,
//  - refreshes the session once on a 401 (single-flight, so two parallel calls never reuse a refresh token),
//  - records every call in a log that the Inspector page displays.
// The login (access + refresh token) is kept in sessionStorage so a page reload keeps you signed in.
// That is fine for learning; for production, keep the refresh token in an HttpOnly cookie instead.

const BASE = (import.meta.env.VITE_API_BASE || "") + "/api/v1";
const KEY = "ff_login";

export class ApiError extends Error {
  constructor(status, data, retryAfter = null) {
    super((data && data.message) || `HTTP ${status}`);
    this.status = status;
    this.data = data;
    this.retryAfter = retryAfter;
  }
}

const subscribers = new Set();
let login = readStored();
let calls = [];
let seq = 0;

function readStored() {
  try { return JSON.parse(sessionStorage.getItem(KEY)); } catch { return null; }
}
function notify() { subscribers.forEach((f) => f()); }

export function subscribe(f) { subscribers.add(f); return () => subscribers.delete(f); }
export const getLogin = () => login;
export const getCalls = () => calls;

export function setLogin(next) {
  login = next || null;
  if (login) sessionStorage.setItem(KEY, JSON.stringify(login)); else sessionStorage.removeItem(KEY);
  notify();
}

export function claims(token) {
  try {
    const part = token.split(".")[1].replace(/-/g, "+").replace(/_/g, "/");
    return JSON.parse(atob(part));
  } catch { return null; }
}

async function send(method, path, body, token) {
  const started = performance.now();
  const headers = {};
  if (body !== undefined) headers["Content-Type"] = "application/json";
  if (token) headers.Authorization = `Bearer ${token}`;
  let res;
  try {
    res = await fetch(BASE + path, { method, headers, body: body === undefined ? undefined : JSON.stringify(body) });
  } catch (e) {
    calls = [{ id: ++seq, at: new Date(), method, path, status: 0, ms: 0, request: body, response: String(e), retryAfter: null, authed: !!token }, ...calls].slice(0, 100);
    notify();
    throw new ApiError(0, { code: "NETWORK", message: "Cannot reach the backend. Is it running on port 8080?" });
  }
  const text = await res.text();
  let data = null;
  if (text) { try { data = JSON.parse(text); } catch { data = text; } }
  const retryAfter = parseRetryAfter(res.headers.get("Retry-After"));
  calls = [{ id: ++seq, at: new Date(), method, path, status: res.status, ms: Math.round(performance.now() - started),
    request: body, response: data, retryAfter, authed: !!token }, ...calls].slice(0, 100);
  notify();
  return { ok: res.ok, status: res.status, data, retryAfter };
}

function parseRetryAfter(value) {
  // Retry-After is either delta-seconds or an HTTP date; our backend sends seconds.
  if (!value) return null;
  const trimmed = value.trim();
  if (/^\d+$/.test(trimmed)) return Number(trimmed);
  const at = Date.parse(trimmed);
  return Number.isNaN(at) ? null : Math.max(0, Math.ceil((at - Date.now()) / 1000));
}

let refreshing = null;
export function refreshSession() {
  if (!login || !login.refreshToken) return Promise.resolve(false);
  if (!refreshing) {
    refreshing = (async () => {
      try {
        const r = await send("POST", "/auth/refresh", { refreshToken: login.refreshToken }, null);
        if (r.ok) { setLogin(r.data); return true; }
      } catch { /* network error: treat as failed */ }
      setLogin(null);
      return false;
    })().finally(() => { refreshing = null; });
  }
  return refreshing;
}

export async function api(method, path, body, opts = {}) {
  const auth = opts.auth !== false;
  let r = await send(method, path, body, auth && login ? login.accessToken : null);
  if (r.status === 401 && auth && login && login.refreshToken && (await refreshSession())) {
    r = await send(method, path, body, login.accessToken);
  }
  if (!r.ok) throw new ApiError(r.status, r.data, r.retryAfter);
  return r.data;
}

export const get = (p) => api("GET", p);
export const post = (p, b) => api("POST", p, b === undefined ? {} : b);
export const patch = (p, b) => api("PATCH", p, b);
export const put = (p, b) => api("PUT", p, b);
export const del = (p) => api("DELETE", p);

export function qs(params) {
  const q = Object.entries(params).filter(([, v]) => v !== "" && v !== undefined && v !== null)
    .map(([k, v]) => `${encodeURIComponent(k)}=${encodeURIComponent(v)}`).join("&");
  return q ? `?${q}` : "";
}

export async function signOut() {
  const refreshToken = login && login.refreshToken;
  setLogin(null);
  if (refreshToken) { try { await api("POST", "/auth/logout", { refreshToken }, { auth: false }); } catch { /* ignore */ } }
}

export async function signOutEverywhere() {
  try { await api("POST", "/auth/logout-all", {}); } catch { /* ignore */ }
  setLogin(null);
}

// helpers for forms
export const iso = (localValue) => (localValue ? new Date(localValue).toISOString() : undefined);
export const num = (v) => (v === "" || v === undefined ? undefined : Number(v));
