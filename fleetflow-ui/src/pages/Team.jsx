import { useState } from "react";
import { del, get, patch, post, put } from "../api.js";
import { Badge, ErrorBox, Field, Loading, Notice, Panel, ROLES, Table, fmt, useAction, useForm, useLoad } from "../ui.jsx";

function Members() {
  const list = useLoad(() => get("/memberships"), []);
  const [run, st] = useAction();
  const update = (m, change) => run(async () => { await patch(`/memberships/${m.id}`, change); list.reload(); });
  const copy = (text) => navigator.clipboard && navigator.clipboard.writeText(text);
  return (
    <Panel title="Members" actions={<button className="ghost small" onClick={list.reload}>Reload</button>}>
      <Loading state={list} />
      <ErrorBox error={st.error} />
      {list.data && <Table rows={list.data} columns={[
        { label: "Email", key: "email" }, { label: "Name", key: "name" },
        { label: "Role", render: (m) => <select value={m.role} onChange={(e) => update(m, { role: e.target.value })}>{ROLES.map((r) => <option key={r}>{r}</option>)}</select> },
        { label: "Status", render: (m) => (
          <span className="row"><Badge tone={m.status === "ACTIVE" ? "ok" : "bad"}>{m.status}</Badge>
            <button className="ghost small" onClick={() => update(m, { status: m.status === "ACTIVE" ? "SUSPENDED" : "ACTIVE" })}>{m.status === "ACTIVE" ? "Suspend" : "Reactivate"}</button></span>) },
        { label: "User id", render: (m) => <span className="row"><span className="mono">{m.userId.slice(0, 8)}</span><button className="ghost small" onClick={() => copy(m.userId)}>Copy</button></span> },
      ]} />}
      <p className="muted">Role and status changes apply at once: the backend re-checks the membership on every request. Copy a DRIVER's user id to link it to a driver on the Fleet page, or a CUSTOMER_USER's id to a customer.</p>
    </Panel>
  );
}

function Invitations() {
  const list = useLoad(() => get("/invitations?size=50"), []);
  const [f, bind, setF] = useForm({ email: "", role: "DISPATCHER" });
  const [run, st] = useAction();
  const [created, setCreated] = useState(null);
  const invite = (e) => {
    e.preventDefault();
    run(async () => { setCreated(await post("/invitations", { email: f.email, role: f.role })); setF({ ...f, email: "" }); list.reload(); });
  };
  const revoke = (i) => run(async () => { await del(`/invitations/${i.id}`); list.reload(); });
  return (
    <Panel title="Invitations">
      <form className="form" onSubmit={invite}>
        <Field label="Email"><input type="email" {...bind("email")} required /></Field>
        <Field label="Role"><select {...bind("role")}>{ROLES.map((r) => <option key={r}>{r}</option>)}</select></Field>
        <button disabled={st.busy}>Invite</button>
      </form>
      <ErrorBox error={st.error} />
      {created && (created.token
        ? <Notice tone="ok">Invitation created. The token is shown because the backend exposes it (development setting). Link: <span className="mono">{window.location.origin}/accept-invitation?token={created.token}</span></Notice>
        : <Notice tone="ok">Invitation created. The token is not returned by the API; it was sent by email (development: see the backend console, [DEV MAIL]).</Notice>)}
      <Loading state={list} />
      {list.data && <Table rows={list.data.content} empty="No invitation yet." columns={[
        { label: "Email", key: "email" }, { label: "Role", key: "role" },
        { label: "Status", render: (i) => <Badge>{i.status}</Badge> }, { label: "Expires", render: (i) => fmt(i.expiresAt) },
        { label: "", render: (i) => i.status === "PENDING" && <button className="danger small" onClick={() => revoke(i)}>Revoke</button> },
      ]} />}
    </Panel>
  );
}

function Company() {
  const t = useLoad(() => get("/tenant"), []);
  const [f, bind, setF] = useForm({ name: "", contactEmail: "", contactPhone: "" });
  const [loaded, setLoaded] = useState(false);
  const [run, st] = useAction();
  if (t.data && !loaded) { setF({ name: t.data.name, contactEmail: t.data.contactEmail || "", contactPhone: t.data.contactPhone || "" }); setLoaded(true); }
  const save = (e) => { e.preventDefault(); run(async () => { await put("/tenant", { name: f.name, contactEmail: f.contactEmail || undefined, contactPhone: f.contactPhone || undefined }); t.reload(); }); };
  return (
    <Panel title="Company profile">
      <Loading state={t} />
      <form className="form" onSubmit={save}>
        <Field label="Name"><input {...bind("name")} required /></Field>
        <Field label="Contact email"><input type="email" {...bind("contactEmail")} /></Field>
        <Field label="Contact phone"><input {...bind("contactPhone")} /></Field>
        <button disabled={st.busy}>Save</button>
      </form>
      <ErrorBox error={st.error} />
    </Panel>
  );
}

export default function Team() {
  return (
    <div className="grid">
      <Members />
      <div className="grid cols-2"><Invitations /><Company /></div>
    </div>
  );
}
