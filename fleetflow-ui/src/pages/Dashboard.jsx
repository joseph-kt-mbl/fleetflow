import { get } from "../api.js";
import { Badge, Loading, Panel, useLoad } from "../ui.jsx";

function Bars({ data }) {
  const entries = Object.entries(data || {});
  const max = Math.max(1, ...entries.map(([, v]) => v));
  if (entries.length === 0) return <p className="muted">No data in this period.</p>;
  return entries.map(([k, v]) => (
    <div className="bar" key={k}>
      <span className="label">{k}</span>
      <span className="fill" style={{ width: `${(v / max) * 60}%` }} />
      <span>{v}</span>
    </div>
  ));
}

export default function Dashboard() {
  const ship = useLoad(() => get("/analytics/shipments"), []);
  const fleet = useLoad(() => get("/analytics/fleet-utilization"), []);
  const perf = useLoad(() => get("/analytics/delivery-performance"), []);
  const notes = useLoad(() => get("/notifications?unreadOnly=true&size=5"), []);
  const tenant = useLoad(() => get("/tenant"), []);
  return (
    <div className="grid cols-3">
      <Panel title="Shipments by status (last 30 days)">
        <Loading state={ship} />
        {ship.data && <><div className="stat">{ship.data.total}</div><Bars data={ship.data.byStatus} /></>}
      </Panel>
      <Panel title="Fleet utilisation">
        <Loading state={fleet} />
        {fleet.data && <>
          <div className="stat">{fleet.data.vehicleUtilizationPercent}%</div>
          <p className="muted">{fleet.data.activeAssignments} active assignments</p>
          <h3>Vehicles</h3><Bars data={fleet.data.vehiclesByStatus} />
          <h3>Drivers</h3><Bars data={fleet.data.driversByStatus} />
        </>}
      </Panel>
      <Panel title="Delivery performance (last 30 days)">
        <Loading state={perf} />
        {perf.data && <>
          <div className="stat">{perf.data.onTimePercent}% on time</div>
          <p>{perf.data.delivered} delivered, {perf.data.onTime} on time</p>
          <p className="muted">average lead time {perf.data.averageLeadTimeHours} h (creation to delivery)</p>
        </>}
      </Panel>
      <Panel title="Unread notifications">
        <Loading state={notes} />
        {notes.data && (notes.data.content.length === 0 ? <p className="muted">All caught up.</p> :
          notes.data.content.map((n) => <p key={n.id}><strong>{n.title}</strong><br /><span className="muted">{n.message}</span></p>))}
      </Panel>
      <Panel title="Company">
        <Loading state={tenant} />
        {tenant.data && <>
          <p><strong>{tenant.data.name}</strong> <Badge tone={tenant.data.status === "ACTIVE" ? "ok" : "warn"}>{tenant.data.status}</Badge></p>
          <p className="muted">{tenant.data.contactEmail || "no contact email"}</p>
        </>}
      </Panel>
    </div>
  );
}
