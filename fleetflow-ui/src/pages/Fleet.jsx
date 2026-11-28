import { useState } from "react";
import { get, num, patch, post } from "../api.js";
import { Badge, ErrorBox, Field, Loading, Panel, Table, Tabs, fmt, useAction, useForm, useLoad } from "../ui.jsx";

const tone = (s) => (["AVAILABLE", "ACTIVE", "COMPLETED"].includes(s) ? "ok" : ["MAINTENANCE", "ON_LEAVE", "IN_PROGRESS", "PLANNED", "ACCEPTED"].includes(s) ? "warn" : ["INACTIVE", "CANCELLED", "FAILED"].includes(s) ? "bad" : "");

function History({ title, path }) {
  const h = useLoad(() => get(path), [path]);
  return (
    <Panel title={title}>
      <Loading state={h} />
      {h.data && <Table rows={h.data.content} empty="No assignments yet." columns={[
        { label: "Shipment", key: "shipmentReference" },
        { label: "Planned start", render: (a) => fmt(a.plannedStart) },
        { label: "Planned end", render: (a) => fmt(a.plannedEnd) },
        { label: "Status", render: (a) => <Badge tone={tone(a.status)}>{a.status}</Badge> },
        { label: "Note", key: "cancelReason" },
      ]} />}
    </Panel>
  );
}

function Vehicles() {
  const list = useLoad(() => get("/vehicles?size=100"), []);
  const [sel, setSel] = useState(null);
  const [run, st] = useAction();
  const [f, bind, setF] = useForm({ registrationNumber: "", make: "", model: "", type: "TRUCK", capacityKg: "5000", capacityVolume: "" });
  const create = (e) => {
    e.preventDefault();
    run(async () => {
      await post("/vehicles", { ...f, capacityKg: num(f.capacityKg), capacityVolume: num(f.capacityVolume) });
      setF({ ...f, registrationNumber: "" }); list.reload();
    });
  };
  const setStatus = (v, status) => run(async () => { await patch(`/vehicles/${v.id}`, { status }); list.reload(); });
  return (
    <div className="grid">
      <Panel title="Register a vehicle">
        <form className="form" onSubmit={create}>
          <Field label="Registration"><input {...bind("registrationNumber")} required /></Field>
          <Field label="Make"><input {...bind("make")} required /></Field>
          <Field label="Model"><input {...bind("model")} required /></Field>
          <Field label="Type"><select {...bind("type")}>{["VAN", "TRUCK", "PICKUP", "TRAILER", "OTHER"].map((t) => <option key={t}>{t}</option>)}</select></Field>
          <Field label="Capacity (kg)"><input type="number" step="0.01" {...bind("capacityKg")} required /></Field>
          <Field label="Volume (m3)"><input type="number" step="0.01" {...bind("capacityVolume")} /></Field>
          <button disabled={st.busy}>Add vehicle</button>
        </form>
        <ErrorBox error={st.error} />
      </Panel>
      <Panel title="Vehicles" actions={<button className="ghost small" onClick={list.reload}>Reload</button>}>
        <Loading state={list} />
        {list.data && <Table rows={list.data.content} selectedId={sel} onRowClick={(v) => setSel(v.id)} columns={[
          { label: "Registration", key: "registrationNumber" },
          { label: "Vehicle", render: (v) => `${v.make} ${v.model}` },
          { label: "Type", key: "type" },
          { label: "Capacity", render: (v) => `${v.capacityKg} kg` },
          { label: "Status", render: (v) => v.status === "ASSIGNED" ? <Badge tone="warn">ASSIGNED</Badge> : (
              <select value={v.status} onClick={(e) => e.stopPropagation()} onChange={(e) => setStatus(v, e.target.value)}>
                {["AVAILABLE", "MAINTENANCE", "INACTIVE"].map((s) => <option key={s}>{s}</option>)}
              </select>) },
        ]} />}
        <p className="muted">ASSIGNED is managed by dispatch. Click a row to see its assignment history.</p>
      </Panel>
      {sel && <History title="Vehicle assignment history" path={`/vehicles/${sel}/assignments?size=50`} />}
    </div>
  );
}

function Drivers() {
  const list = useLoad(() => get("/drivers?size=100"), []);
  const [sel, setSel] = useState(null);
  const [run, st] = useAction();
  const [f, bind, setF] = useForm({ firstName: "", lastName: "", phone: "", email: "", licenseNumber: "", licenseExpiry: "2099-01-01", userId: "" });
  const create = (e) => {
    e.preventDefault();
    run(async () => {
      await post("/drivers", { ...f, phone: f.phone || undefined, email: f.email || undefined, userId: f.userId || undefined });
      setF({ ...f, firstName: "", lastName: "", licenseNumber: "", userId: "" }); list.reload();
    });
  };
  const setStatus = (d, status) => run(async () => { await patch(`/drivers/${d.id}`, { status }); list.reload(); });
  return (
    <div className="grid">
      <Panel title="Register a driver">
        <form className="form" onSubmit={create}>
          <Field label="First name"><input {...bind("firstName")} required /></Field>
          <Field label="Last name"><input {...bind("lastName")} required /></Field>
          <Field label="Phone"><input {...bind("phone")} /></Field>
          <Field label="Email"><input type="email" {...bind("email")} /></Field>
          <Field label="Licence number"><input {...bind("licenseNumber")} required /></Field>
          <Field label="Licence expiry"><input type="date" {...bind("licenseExpiry")} required /></Field>
          <Field label="Linked user id" hint="Team page: a DRIVER member's user id"><input {...bind("userId")} /></Field>
          <button disabled={st.busy}>Add driver</button>
        </form>
        <ErrorBox error={st.error} />
      </Panel>
      <Panel title="Drivers" actions={<button className="ghost small" onClick={list.reload}>Reload</button>}>
        <Loading state={list} />
        {list.data && <Table rows={list.data.content} selectedId={sel} onRowClick={(d) => setSel(d.id)} columns={[
          { label: "Name", render: (d) => `${d.firstName} ${d.lastName}` },
          { label: "Licence", render: (d) => `${d.licenseNumber} (to ${d.licenseExpiry})` },
          { label: "Login", render: (d) => (d.userId ? <span className="mono">{d.userId.slice(0, 8)}</span> : <span className="muted">none</span>) },
          { label: "Status", render: (d) => (
              <select value={d.status} onClick={(e) => e.stopPropagation()} onChange={(e) => setStatus(d, e.target.value)}>
                {["ACTIVE", "ON_LEAVE", "INACTIVE"].map((s) => <option key={s}>{s}</option>)}
              </select>) },
        ]} />}
      </Panel>
      {sel && <History title="Driver assignment history" path={`/drivers/${sel}/assignments?size=50`} />}
    </div>
  );
}

export default function Fleet() {
  const [tab, setTab] = useState("vehicles");
  return (
    <>
      <Tabs tabs={[["vehicles", "Vehicles"], ["drivers", "Drivers"]]} value={tab} onChange={setTab} />
      {tab === "vehicles" ? <Vehicles /> : <Drivers />}
    </>
  );
}
