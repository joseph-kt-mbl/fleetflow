import { useState } from "react";
import { get, iso, num, post, patch, qs } from "../api.js";
import { Badge, ErrorBox, Field, Json, Loading, Notice, Panel, Table, fmt, useAction, useForm, useLoad } from "../ui.jsx";

export const statusTone = (s) => (["DELIVERED"].includes(s) ? "ok" : ["CANCELLED", "DELIVERY_FAILED"].includes(s) ? "bad" : ["ON_HOLD", "DRAFT"].includes(s) ? "warn" : "");

export function localInput(daysFromNow, hour) {
  const d = new Date(); d.setDate(d.getDate() + daysFromNow); d.setHours(hour, 0, 0, 0);
  const p = (n) => String(n).padStart(2, "0");
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}T${p(d.getHours())}:00`;
}

function Place({ title, f, bind, prefix, addresses, purpose }) {
  const usable = (addresses || []).filter((a) => a.active && (a.purpose === "BOTH" || a.purpose === purpose));
  const saved = f[`${prefix}AddressId`];
  return (
    <>
      <Field label={`${title}: saved address`} hint="Copied into the shipment as a snapshot">
        <select {...bind(`${prefix}AddressId`)}>
          <option value="">Type it instead</option>
          {usable.map((a) => <option key={a.id} value={a.id}>{a.label} - {a.city}</option>)}
        </select>
      </Field>
      {!saved && <>
        <Field label={`${title}: address`}><input {...bind(`${prefix}Address`)} required /></Field>
        <Field label="City"><input {...bind(`${prefix}City`)} required /></Field>
        <Field label="Country"><input {...bind(`${prefix}Country`)} required /></Field>
      </>}
    </>
  );
}

function NewShipment({ onCreated }) {
  const customers = useLoad(() => get("/customers?status=ACTIVE&size=100"), []);
  const [f, bind, setF] = useForm({
    customerId: "", pickupAddressId: "", pickupAddress: "", pickupCity: "", pickupCountry: "DZ",
    destinationAddressId: "", destinationAddress: "", destinationCity: "", destinationCountry: "DZ",
    cargoDescription: "", weightKg: "", volume: "", pickupAt: localInput(1, 8), deliverBy: localInput(2, 8), submit: true,
  });
  const addresses = useLoad(() => (f.customerId ? get(`/customers/${f.customerId}/addresses`) : Promise.resolve([])), [f.customerId]);
  const [run, st] = useAction();
  const create = (e) => {
    e.preventDefault();
    const body = { customerId: f.customerId, cargoDescription: f.cargoDescription, weightKg: num(f.weightKg), volume: num(f.volume),
      requestedPickupAt: iso(f.pickupAt), requestedDeliveryBy: iso(f.deliverBy), submit: f.submit };
    if (f.pickupAddressId) body.pickupAddressId = f.pickupAddressId; else body.pickup = { address: f.pickupAddress, city: f.pickupCity, country: f.pickupCountry };
    if (f.destinationAddressId) body.destinationAddressId = f.destinationAddressId; else body.destination = { address: f.destinationAddress, city: f.destinationCity, country: f.destinationCountry };
    run(async () => { const s = await post("/shipments", body); onCreated(s); setF({ ...f, cargoDescription: "", pickupAddressId: "", destinationAddressId: "" }); });
  };
  return (
    <Panel title="New shipment">
      <form className="form" onSubmit={create}>
        <Field label="Customer">
          <select {...bind("customerId")} required>
            <option value="">Choose...</option>
            {customers.data && customers.data.content.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
          </select>
        </Field>
        <Place title="Pickup" f={f} bind={bind} prefix="pickup" addresses={addresses.data} purpose="PICKUP" />
        <Place title="Destination" f={f} bind={bind} prefix="destination" addresses={addresses.data} purpose="DELIVERY" />
        <Field label="Cargo"><input {...bind("cargoDescription")} required /></Field>
        <Field label="Weight (kg)"><input type="number" step="0.01" {...bind("weightKg")} /></Field>
        <Field label="Volume (m3)"><input type="number" step="0.01" {...bind("volume")} /></Field>
        <Field label="Requested pickup"><input type="datetime-local" {...bind("pickupAt")} required /></Field>
        <Field label="Deliver by"><input type="datetime-local" {...bind("deliverBy")} required /></Field>
        <label className="field check"><input type="checkbox" checked={f.submit} onChange={bind("submit").onChange} /><span>Submit for dispatch now</span></label>
        <button disabled={st.busy}>Create shipment</button>
      </form>
      <ErrorBox error={st.error} />
    </Panel>
  );
}

function Detail({ id, onChanged }) {
  const s = useLoad(() => get(`/shipments/${id}`), [id]);
  const t = useLoad(() => get(`/shipments/${id}/tracking`), [id]);
  const a = useLoad(() => get(`/shipments/${id}/assignments`), [id]);
  const [run, st] = useAction();
  const [reason, setReason] = useState("");
  const [p, bind] = useForm({ status: "PICKED_UP", note: "", latitude: "", longitude: "" });
  const reload = () => { s.reload(); t.reload(); a.reload(); onChanged(); };
  const act = (path, body) => run(async () => { await post(`/shipments/${id}/${path}`, body); reload(); });
  const progress = (e) => {
    e.preventDefault();
    run(async () => {
      await post(`/shipments/${id}/status-updates`, { status: p.status, note: p.note || undefined, latitude: num(p.latitude), longitude: num(p.longitude) });
      reload();
    });
  };
  const status = s.data && s.data.status;
  return (
    <Panel title={s.data ? `Shipment ${s.data.reference}` : "Shipment"} actions={s.data && <Badge tone={statusTone(status)}>{status}</Badge>}>
      <Loading state={s} />
      {s.data && <div className="stack">
        <div className="grid cols-2">
          <div>
            <p><strong>From</strong> {s.data.pickup.address}, {s.data.pickup.city} {s.data.pickupAddressId && <Badge>copied from saved</Badge>}</p>
            <p><strong>To</strong> {s.data.destination.address}, {s.data.destination.city} {s.data.destinationAddressId && <Badge>copied from saved</Badge>}</p>
            <p><strong>Cargo</strong> {s.data.cargoDescription} ({s.data.weightKg ?? "?"} kg)</p>
            <p className="muted">pickup {fmt(s.data.requestedPickupAt)} - deliver by {fmt(s.data.requestedDeliveryBy)}</p>
          </div>
          <div className="stack">
            <Field label="Reason (hold / cancel)"><input value={reason} onChange={(e) => setReason(e.target.value)} /></Field>
            <div className="row">
              <button className="ghost small" disabled={!["DRAFT", "DELIVERY_FAILED"].includes(status)} onClick={() => act("submit")}>Submit</button>
              <button className="ghost small" disabled={status !== "PENDING_DISPATCH" || !reason} onClick={() => act("hold", { reason })}>Hold</button>
              <button className="ghost small" disabled={status !== "ON_HOLD"} onClick={() => act("release")}>Release</button>
              <button className="danger small" disabled={["DELIVERED", "CANCELLED"].includes(status) || !reason} onClick={() => act("cancel", { reason })}>Cancel</button>
            </div>
          </div>
        </div>
        <ErrorBox error={st.error} />
        <h3>Report progress (driver or staff)</h3>
        <form className="form" onSubmit={progress}>
          <Field label="Status"><select {...bind("status")}>{["PICKED_UP", "IN_TRANSIT", "DELIVERED", "DELIVERY_FAILED"].map((x) => <option key={x}>{x}</option>)}</select></Field>
          <Field label="Note"><input {...bind("note")} /></Field>
          <Field label="Latitude"><input type="number" step="any" {...bind("latitude")} /></Field>
          <Field label="Longitude"><input type="number" step="any" {...bind("longitude")} /></Field>
          <button disabled={st.busy}>Send update</button>
        </form>
        <div className="grid cols-2">
          <div>
            <h3>Status history</h3>
            <Loading state={t} />
            {t.data && <ul className="timeline">{t.data.history.map((h, i) => <li key={i}>{h.from ? `${h.from} -> ` : ""}<strong>{h.to}</strong> <span className="muted">{fmt(h.changedAt)} {h.note}</span></li>)}</ul>}
            {t.data && t.data.lastLocation && <Notice>Last position {t.data.lastLocation.latitude}, {t.data.lastLocation.longitude} at {fmt(t.data.lastLocation.observedAt)}</Notice>}
          </div>
          <div>
            <h3>Assignments</h3>
            <Loading state={a} />
            {a.data && <Table rows={a.data} empty="Not assigned yet." columns={[
              { label: "Status", render: (x) => <Badge>{x.status}</Badge> },
              { label: "Window", render: (x) => `${fmt(x.plannedStart)} - ${fmt(x.plannedEnd)}` },
              { label: "Note", key: "cancelReason" },
            ]} />}
          </div>
        </div>
      </div>}
    </Panel>
  );
}

export default function Shipments() {
  const [status, setStatus] = useState("");
  const list = useLoad(() => get(`/shipments${qs({ status, size: 100 })}`), [status]);
  const [sel, setSel] = useState(null);
  return (
    <div className="grid">
      <NewShipment onCreated={(s) => { list.reload(); setSel(s.id); }} />
      <Panel title="Shipments" actions={
        <>
          <select value={status} onChange={(e) => setStatus(e.target.value)}>
            <option value="">All statuses</option>
            {["DRAFT", "PENDING_DISPATCH", "ASSIGNED", "PICKED_UP", "IN_TRANSIT", "DELIVERED", "CANCELLED", "DELIVERY_FAILED", "ON_HOLD"].map((x) => <option key={x}>{x}</option>)}
          </select>
          <button className="ghost small" onClick={list.reload}>Reload</button>
        </>}>
        <Loading state={list} />
        {list.data && <Table rows={list.data.content} selectedId={sel} onRowClick={(s) => setSel(s.id)} columns={[
          { label: "Reference", key: "reference" },
          { label: "Route", render: (s) => `${s.pickup.city} -> ${s.destination.city}` },
          { label: "Cargo", key: "cargoDescription" },
          { label: "Deliver by", render: (s) => fmt(s.requestedDeliveryBy) },
          { label: "Status", render: (s) => <Badge tone={statusTone(s.status)}>{s.status}</Badge> },
        ]} />}
      </Panel>
      {sel && <Detail id={sel} onChanged={list.reload} />}
    </div>
  );
}
