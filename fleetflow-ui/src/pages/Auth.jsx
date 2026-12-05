import { useState ,useEffect} from "react";
import { api, setLogin } from "../api.js";
import { ErrorBox, Field, Notice, Panel, Tabs, useAction, useForm } from "../ui.jsx";

const MODES = [
  ["signin", "Sign in"], ["register", "Register company"],
  ["google-register", "Register company"]
  ,["forgot", "Forgot password"],
  ["reset", "Reset password"], ["verify", "Verify email"], ["accept", "Accept invitation"],
];

// Links sent by email look like /reset-password?token=..., /verify-email?token=..., /accept-invitation?token=...
function initialMode() {
  const p = window.location.pathname;
  if (p.startsWith("/reset-password")) return "reset";
  if (p.startsWith("/verify-email")) return "verify";
  if (p.startsWith("/accept-invitation")) return "accept";
  if (p.startsWith("/oauth/register-company")) return "google-register";
  return "signin";
}

export default function Auth() {
  const [mode, setMode] = useState(initialMode());
  const [message, setMessage] = useState("");
  const [needsVerification, setNeedsVerification] = useState(false);
  const [run, st] = useAction();
  const [f, bind, setF] = useForm({
    email: "", password: "", companyName: "", ownerName: "", name: "", newPassword: "",
    token: new URLSearchParams(window.location.search).get("token") || "",
  });

  useEffect(() => {
    if (mode !== "google-register") return;

    api("GET", "/auth/oauth/registration-details", undefined, { auth: false })
        .then((data) => {
          setF((v) => ({
            ...v,
            email: data.email,
            ownerName: data.name,
          }));
        })
        .catch((err) => {
          setMessage(err.message || "Google registration session expired.");
        });
  }, [mode]);

  const go = (m) => { setMode(m); setMessage(""); setNeedsVerification(false); };
  const done = (text) => { setMessage(text); window.history.replaceState({}, "", "/"); };

  const googleLogin = () => {
    const intent = mode === "register" ? "register" : "login";

    window.location.href =
        `http://localhost:8080/oauth2/authorization/google?intent=${intent}`;
  };

  const submit = (e) => {
    e.preventDefault();
    setMessage(""); setNeedsVerification(false);
    run(async () => {
      try {
        if (mode === "signin") setLogin(await api("POST", "/auth/login", { email: f.email, password: f.password }, { auth: false }));
        if (mode === "register") {
          const r = await api("POST", "/auth/register-company", { companyName: f.companyName, ownerName: f.ownerName, ownerEmail: f.email, password: f.password }, { auth: false });
          if (r.accessToken) setLogin(r); else { setMessage(r.message); setNeedsVerification(true); }
        }if (mode === "google-register") {
          setLogin(await api("POST", "/auth/oauth/register-company", {
            companyName: f.companyName,
            ownerName: f.ownerName,
          }, { auth: false }));
        }
        if (mode === "forgot") setMessage((await api("POST", "/auth/forgot-password", { email: f.email }, { auth: false })).message);
        if (mode === "reset") {
          await api("POST", "/auth/reset-password", { token: f.token, newPassword: f.newPassword }, { auth: false });
          done("Password changed. You can sign in with the new password."); setMode("signin");
        }
        if (mode === "verify") {
          await api("POST", "/auth/verify-email", { token: f.token }, { auth: false });
          done("Email verified. Your workspace is active, you can sign in."); setMode("signin");
        }
        if (mode === "accept") setLogin(await api("POST", "/invitations/accept", { token: f.token, name: f.name, password: f.password }, { auth: false }));
      } catch (err) {
        if (err.data && err.data.code === "EMAIL_NOT_VERIFIED") setNeedsVerification(true);
        throw err;
      }
    });
  };

  const resend = () => run(async () => {
    const r = await api("POST", "/auth/resend-verification", { email: f.email }, { auth: false });
    setMessage(r.message);
  });

  return (
    <div className="auth">
      <Panel title="FleetFlow">
        <Tabs tabs={MODES} value={mode} onChange={go} />
        <form className="stack" onSubmit={submit}>
          {["register", "google-register"].includes(mode) && <>
            <Field label="Company name"><input {...bind("companyName")} required /></Field>
            <Field label="Your name"><input {...bind("ownerName")} required /></Field>
          </>}
          {mode === "accept" && <Field label="Your name" hint="Needed only if you do not have an account yet"><input {...bind("name")} /></Field>}
          {["signin", "register", "forgot", "google-register"].includes(mode) && (
              <Field label="Email">
                <input
                    type="email"
                    {...bind("email")}
                    required
                    readOnly={mode === "google-register"}
                />
              </Field>
          )}
          {["reset", "verify", "accept"].includes(mode) && <Field label="Token" hint="Paste it or open the link from the email"><input {...bind("token")} required /></Field>}
          {["signin", "register", "accept"].includes(mode) && <Field label="Password" hint={mode !== "signin" ? "At least 10 characters" : undefined}><input type="password" {...bind("password")} required /></Field>}
          {mode === "reset" && <Field label="New password" hint="At least 10 characters"><input type="password" {...bind("newPassword")} required /></Field>}
          <button disabled={st.busy}>{MODES.find((m) => m[0] === mode)[1]}</button>
        </form>
        {["signin", "register"].includes(mode) && (
            <button
                type="button"
                className="ghost"
                onClick={googleLogin}
            >
              Continue with Google
            </button>
        )}
        <div className="stack" style={{ marginTop: 12 }}>
          <ErrorBox error={st.error} />
          <Notice tone="ok">{message}</Notice>
          {needsVerification && <div className="row"><span className="muted">Did not get the email?</span><button type="button" className="ghost small" onClick={resend}>Resend verification</button></div>}
          {mode === "signin" && <p className="muted">New here? Use "Register company". In development the emailed links are written to the backend console ([DEV MAIL]).</p>}
        </div>
      </Panel>
    </div>
  );
}
