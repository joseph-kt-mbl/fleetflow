import { useState } from "react";
import { del, get, patch, post } from "../api.js";
import { Badge, ErrorBox, Field, Loading, Panel, Table, useAction, useForm, useLoad } from "../ui.jsx";

function Contacts({ customerId }) {
  const list = useLoad(() => get(`/customers/${customerId}/contacts`), [customerId]);
  const [run, st] = useAction();
  const [f, bind, setF] = useForm({ name: "", jobTitle: "", email: "", phone: "", primary: false });
  const add = (e) => {
    e.preventDefault();
    run(async () => {
      await post(`/customers/${customerId}/contacts`, { name: f.name, jobTitle: f.jobTitle || undefined, email: f.email || undefined, phone: f.phone || undefined, primary: f.primary });
      setF({ name: "", jobTitle: "", email: "", phone: "", primary: false }); list.reload();
    });
  };
  const makePrimary = (c) => run(async () => { await patch(`/customers/${customerId}/contacts/${c.id}`, { primary: true }); list.reload(); });
  const remove = (c) => run(async () => { await del(`/customers/${customerId}/contacts/${c.id}`); list.reload(); });
  return (
    <Panel title="Contact persons">
      <Loading state={list} />
      {list.data && <Table rows={list.data} empty="No contact yet. The first one added becomes primary." columns={[
        { label: "Name", render: (c) => <>{c.name} {c.primary && <Badge tone="ok">primary</Badge>}</> },
        { label: "Job title", key: "jobTitle" }, { label: "Email", key: "email" }, { label: "Phone", key: "phone" },
        { label: "", render: (c) => (
          <span className="row">
            {!c.primary && <button className="ghost small" onClick={() => makePrimary(c)}>Make primary</button>}
            <button className="danger small" onClick={() => remove(c)}>Delete</button>
          </span>) },
      ]} />}
      <form className="form" onSubmit={add} style={{ marginTop: 10 }}>
        <Field label="Name"><input {...bind("name")} required /></Field>
        <Field label="Job title"><input {...bind("jobTitle")} /></Field>
        <Field label="Email"><input type="email" {...bind("email")} /></Field>
        <Field label="Phone"><input {...bind("phone")} /></Field>
        <label className="field check"><input type="checkbox" checked={f.primary} onChange={bind("primary").onChange} /><span>Primary</span></label>
        <button disabled={st.busy}>Add contact</button>
      </form>
      <ErrorBox error={st.error} />
    </Panel>
  );
}

function Addresses({ customerId }) {
  const [all, setAll] = useState(false);
  const list = useLoad(() => get(`/customers/${customerId}/addresses?includeArchived=${all}`), [customerId, all]);
  const [run, st] = useAction();
  const [f, bind, setF] = useForm({ label: "", purpose: "BOTH", address: "", city: "", country: "" });
  const add = (e) => {
    e.preventDefault();
    run(async () => { await post(`/customers/${customerId}/addresses`, f); setF({ ...f, label: "", address: "", city: "" }); list.reload(); });
  };
  const archive = (a) => run(async () => { await del(`/customers/${customerId}/addresses/${a.id}`); list.reload(); });
  return (
    <Panel title="Saved addresses" actions={<label className="row"><input type="checkbox" checked={all} onChange={(e) => setAll(e.target.checked)} /> <span className="muted">show archived</span></label>}>
      <Loading state={list} />
      {list.data && <Table rows={list.data} empty="No saved address." columns={[
        { label: "Label", render: (a) => <>{a.label} {!a.active && <Badge tone="bad">archived</Badge>}</> },
        { label: "Use", key: "purpose" },
        { label: "Address", render: (a) => `${a.address}, ${a.city}, ${a.country}` },
        { label: "", render: (a) => a.active && <button className="danger small" onClick={() => archive(a)}>Archive</button> },
      ]} />}
      <p className="muted">Shipments copy the address text (a snapshot): editing or archiving an address never changes existing shipments.</p>
      <form className="form" onSubmit={add}>
        <Field label="Label"><input {...bind("label")} required /></Field>
        <Field label="Use"><select {...bind("purpose")}>{["PICKUP", "DELIVERY", "BOTH"].map((p) => <option key={p}>{p}</option>)}</select></Field>
        <Field label="Address"><input {...bind("address")} required /></Field>
        <Field label="City"><input {...bind("city")} required /></Field>
        <Field label="Country"><input {...bind("country")} required /></Field>
        <button disabled={st.busy}>Add address</button>
      </form>
      <ErrorBox error={st.error} />
    </Panel>
  );
}

export default function Customers() {
  const list = useLoad(() => get("/customers?size=100"), []);
  const [sel, setSel] = useState(null);
  const [run, st] = useAction();
  const [f, bind, setF] = useForm({ name: "", contactName: "" });
  const create = (e) => {
    e.preventDefault();
    run(async () => { const c = await post("/customers", { name: f.name, contactName: f.contactName }); setF({ name: "", contactName: "" }); list.reload(); setSel(c.id); });
  };
  const archive = (c) => run(async () => { await post(`/customers/${c.id}/archive`); list.reload(); });
  return (
    <div className="grid">
      <Panel title="Customers" actions={
        <form className="row" onSubmit={create}>
          <input placeholder="New customer name" {...bind("name")} required />
          <input placeholder="New contact name" {...bind("contactName")} required />
          <button disabled={st.busy}>Add</button>
        </form>}>
        <ErrorBox error={st.error} />
        <Loading state={list} />
        {list.data && <Table rows={list.data.content} selectedId={sel} onRowClick={(c) => setSel(c.id)} columns={[
          { label: "Name", key: "name" },
          { label: "Status", render: (c) => <Badge tone={c.status === "ACTIVE" ? "ok" : "bad"}>{c.status}</Badge> },
          { label: "Portal login", render: (c) => (c.userId ? <span className="mono">{c.userId.slice(0, 8)}</span> : <span className="muted">none</span>) },
          { label: "", render: (c) => c.status === "ACTIVE" && <button className="danger small" onClick={(e) => { e.stopPropagation(); archive(c); }}>Archive</button> },
        ]} />}
      </Panel>
      {sel ? (
        <div className="grid cols-2">
          <Contacts customerId={sel} />
          <Addresses customerId={sel} />
        </div>
      ) : <p className="muted">Select a customer to manage its contact persons and saved addresses.</p>}
    </div>
  );
}
