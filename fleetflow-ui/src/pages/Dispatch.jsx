import { useState } from "react";
import { get, getLogin, iso, post, qs } from "../api.js";
import { Badge, ErrorBox, Field, Loading, Notice, Panel, Table, fmt, useAction, useLoad } from "../ui.jsx";
import { localInput } from "./Shipments.jsx";

const tone = (s) => (s === "COMPLETED" ? "ok" : ["CANCELLED", "FAILED"].includes(s) ? "bad" : ["IN_PROGRESS", "ACCEPTED", "PLANNED"].includes(s) ? "warn" : "");

function Assign({ onDone }) {
  const queue = useLoad(() => get("/shipments?status=PENDING_DISPATCH&size=50"), []);
  const [shipmentId, setShipmentId] = useState("");
  const [start, setStart] = useState(localInput(1, 8));
  const [end, setEnd] = useState(localInput(1, 20));
  const [driverId, setDriverId] = useState("");
  const [vehicleId, setVehicleId] = useState("");
  const [eligible, setEligible] = useState(null);
  const [run, st] = useAction();
  const find = () => run(async () => {
    setEligible(await get(`/dispatch/eligible${qs({ shipmentId, start: iso(start), end: iso(end) })}`));
    setDriverId(""); setVehicleId("");
  });
  const assign = () => run(async () => {
    await post("/assignments", { shipmentId, driverId, vehicleId, plannedStart: iso(start), plannedEnd: iso(end) });
    setEligible(null); setShipmentId(""); queue.reload(); onDone();
  });
  return (
    <Panel title="Assign a shipment">
      <div className="form">
        <Field label="Shipment awaiting dispatch">
          <select value={shipmentId} onChange={(e) => { setShipmentId(e.target.value); setEligible(null); }}>
            <option value="">Choose...</option>
            {queue.data && queue.data.content.map((s) => <option key={s.id} value={s.id}>{s.reference} - {s.pickup.city} to {s.destination.city} ({s.weightKg ?? "?"} kg)</option>)}
          </select>
        </Field>
        <Field label="Planned start"><input type="datetime-local" value={start} onChange={(e) => setStart(e.target.value)} /></Field>
        <Field label="Planned end"><input type="datetime-local" value={end} onChange={(e) => setEnd(e.target.value)} /></Field>
        <button className="ghost" disabled={!shipmentId || st.busy} onClick={find}>Find eligible resources</button>
      </div>
      {queue.data && queue.data.content.length === 0 && <p className="muted">No shipment is waiting for dispatch.</p>}
      {eligible && (
        <div className="form" style={{ marginTop: 10 }}>
          <Field label={`Driver (${eligible.drivers.length} available)`}>
            <select value={driverId} onChange={(e) => setDriverId(e.target.value)}>
              <option value="">Choose...</option>
              {eligible.drivers.map((d) => <option key={d.id} value={d.id}>{d.firstName} {d.lastName}</option>)}
            </select>
          </Field>
          <Field label={`Vehicle (${eligible.vehicles.length} fit)`}>
            <select value={vehicleId} onChange={(e) => setVehicleId(e.target.value)}>
              <option value="">Choose...</option>
              {eligible.vehicles.map((v) => <option key={v.id} value={v.id}>{v.registrationNumber} - {v.capacityKg} kg</option>)}
            </select>
          </Field>
          <button disabled={!driverId || !vehicleId || st.busy} onClick={assign}>Assign</button>
        </div>
      )}
      <ErrorBox error={st.error} />
      <p className="muted">The backend locks the shipment, driver and vehicle while it checks licence, capacity and overlapping assignments, so two dispatchers cannot double-book.</p>
    </Panel>
  );
}

function Assignments({ refreshKey }) {
  const [status, setStatus] = useState("");
  const list = useLoad(() => get(`/assignments${qs({ status, size: 50 })}`), [status, refreshKey]);
  const drivers = useLoad(() => get("/drivers?size=100"), []);
  const vehicles = useLoad(() => get("/vehicles?size=100"), []);
  const [reason, setReason] = useState("");
  const [re, setRe] = useState(null);
  const [run, st] = useAction();
  const name = (id) => { const d = drivers.data && drivers.data.content.find((x) => x.id === id); return d ? `${d.firstName} ${d.lastName}` : id.slice(0, 8); };
  const plate = (id) => { const v = vehicles.data && vehicles.data.content.find((x) => x.id === id); return v ? v.registrationNumber : id.slice(0, 8); };
  const cancel = (a) => run(async () => { await post(`/assignments/${a.id}/cancel`, { reason }); list.reload(); });
  const reassign = () => run(async () => {
    await post(`/assignments/${re.id}/reassign`, { driverId: re.driverId, vehicleId: re.vehicleId, plannedStart: iso(re.start), plannedEnd: iso(re.end), reason });
    setRe(null); list.reload();
  });
  const open = (a) => setRe({ id: a.id, driverId: a.driverId, vehicleId: a.vehicleId, start: localInput(1, 8), end: localInput(1, 20) });
  return (
    <Panel title="Assignments" actions={
      <>
        <select value={status} onChange={(e) => setStatus(e.target.value)}>
          <option value="">All</option>{["PLANNED", "ACCEPTED", "IN_PROGRESS", "COMPLETED", "FAILED", "CANCELLED"].map((x) => <option key={x}>{x}</option>)}
        </select>
        <button className="ghost small" onClick={list.reload}>Reload</button>
      </>}>
      <div className="row"><Field label="Reason (cancel / reassign)"><input value={reason} onChange={(e) => setReason(e.target.value)} /></Field></div>
      <Loading state={list} />
      {list.data && <Table rows={list.data.content} columns={[
        { label: "Driver", render: (a) => name(a.driverId) }, { label: "Vehicle", render: (a) => plate(a.vehicleId) },
        { label: "Window", render: (a) => `${fmt(a.plannedStart)} - ${fmt(a.plannedEnd)}` },
        { label: "Status", render: (a) => <Badge tone={tone(a.status)}>{a.status}</Badge> },
        { label: "", render: (a) => ["PLANNED", "ACCEPTED"].includes(a.status) && (
          <span className="row">
            <button className="danger small" disabled={!reason} onClick={() => cancel(a)}>Cancel</button>
            <button className="ghost small" onClick={() => open(a)}>Reassign...</button>
          </span>) },
      ]} />}
      {re && (
        <div className="form" style={{ marginTop: 10 }}>
          <Field label="New driver"><select value={re.driverId} onChange={(e) => setRe({ ...re, driverId: e.target.value })}>{drivers.data && drivers.data.content.map((d) => <option key={d.id} value={d.id}>{d.firstName} {d.lastName}</option>)}</select></Field>
          <Field label="New vehicle"><select value={re.vehicleId} onChange={(e) => setRe({ ...re, vehicleId: e.target.value })}>{vehicles.data && vehicles.data.content.map((v) => <option key={v.id} value={v.id}>{v.registrationNumber}</option>)}</select></Field>
          <Field label="Start"><input type="datetime-local" value={re.start} onChange={(e) => setRe({ ...re, start: e.target.value })} /></Field>
          <Field label="End"><input type="datetime-local" value={re.end} onChange={(e) => setRe({ ...re, end: e.target.value })} /></Field>
          <button disabled={!reason || st.busy} onClick={reassign}>Confirm reassign</button>
          <button className="ghost" onClick={() => setRe(null)}>Close</button>
        </div>
      )}
      <ErrorBox error={st.error} />
    </Panel>
  );
}

function DriverDesk() {
  const mine = useLoad(() => get("/assignments/my"), []);
  const hist = useLoad(() => get("/assignments/my/history?size=20"), []);
  const [run, st] = useAction();
  const accept = (a) => run(async () => { await post(`/assignments/${a.assignment.id}/accept`); mine.reload(); });
  const report = (a, status) => run(async () => { await post(`/shipments/${a.shipment.id}/status-updates`, { status }); mine.reload(); hist.reload(); });
  return (
    <Panel title="My assignments (driver)">
      <Loading state={mine} />
      {mine.data && (mine.data.length === 0 ? <p className="muted">Nothing assigned to you right now.</p> : mine.data.map((a) => (
        <div key={a.assignment.id} className="panel stack" style={{ marginBottom: 8 }}>
          <div className="row"><strong>{a.shipment.reference}</strong> <Badge tone={tone(a.assignment.status)}>{a.assignment.status}</Badge>
            <span className="muted">{a.shipment.pickup.city} to {a.shipment.destination.city}, {fmt(a.assignment.plannedStart)}</span></div>
          <div className="row">
            <button className="ghost small" disabled={a.assignment.status !== "PLANNED"} onClick={() => accept(a)}>Accept</button>
            {["PICKED_UP", "IN_TRANSIT", "DELIVERED", "DELIVERY_FAILED"].map((s) => <button key={s} className="ghost small" onClick={() => report(a, s)}>{s}</button>)}
          </div>
        </div>
      )))}
      <ErrorBox error={st.error} />
      <h3>History</h3>
      <Loading state={hist} />
      {hist.data && <Table rows={hist.data.content} empty="No finished assignment yet." columns={[
        { label: "Shipment", key: "shipmentReference" }, { label: "Planned", render: (a) => fmt(a.plannedStart) },
        { label: "Status", render: (a) => <Badge tone={tone(a.status)}>{a.status}</Badge> },
      ]} />}
    </Panel>
  );
}

export default function Dispatch() {
  const [n, setN] = useState(0);
  const role = getLogin().role;
  return (
    <div className="grid">
      {role === "DRIVER" && <DriverDesk />}
      {role !== "DRIVER" && <Notice>Sign in as a DRIVER (Team page: invite one, link its user id to a driver on the Fleet page) to see the driver's desk here.</Notice>}
      <Assign onDone={() => setN(n + 1)} />
      <Assignments refreshKey={n} />
    </div>
  );
}
