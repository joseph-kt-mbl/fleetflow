import { get, post } from "../api.js";
import { Badge, Loading, Panel, Table, useAction, useLoad, ErrorBox, fmt } from "../ui.jsx";

export default function Platform() {
  const list = useLoad(() => get("/platform/tenants?size=100"), []);
  const [run, st] = useAction();
  const act = (t, what) => run(async () => { await post(`/platform/tenants/${t.id}/${what}`); list.reload(); });
  const tone = (s) => (s === "ACTIVE" ? "ok" : s === "SUSPENDED" ? "bad" : "warn");
  return (
    <Panel title="Platform administration: companies" actions={<button className="ghost small" onClick={list.reload}>Reload</button>}>
      <p className="muted">Operational view only. A platform token carries no company, so it cannot read any company's business data.</p>
      <Loading state={list} />
      <ErrorBox error={st.error} />
      {list.data && (
        <Table rows={list.data.content} columns={[
          { label: "Company", key: "name" },
          { label: "Status", render: (t) => <Badge tone={tone(t.status)}>{t.status}</Badge> },
          { label: "Created", render: (t) => fmt(t.createdAt) },
          { label: "", render: (t) => (
            <span className="row">
              <button className="danger small" disabled={t.status === "SUSPENDED"} onClick={() => act(t, "suspend")}>Suspend</button>
              <button className="ghost small" disabled={t.status !== "SUSPENDED"} onClick={() => act(t, "reactivate")}>Reactivate</button>
            </span>) },
        ]} />
      )}
    </Panel>
  );
}
