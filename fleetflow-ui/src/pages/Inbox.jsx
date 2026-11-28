import { useState } from "react";
import { get, post } from "../api.js";
import { Badge, ErrorBox, Loading, Panel, Table, fmt, shortId, useAction, useLoad } from "../ui.jsx";

function Notifications() {
  const [unread, setUnread] = useState(false);
  const list = useLoad(() => get(`/notifications?unreadOnly=${unread}&size=50`), [unread]);
  const [run, st] = useAction();
  const read = (n) => run(async () => { await post(`/notifications/${n.id}/read`); list.reload(); });
  return (
    <Panel title="My notifications" actions={
      <>
        <label className="row"><input type="checkbox" checked={unread} onChange={(e) => setUnread(e.target.checked)} /><span className="muted">unread only</span></label>
        <button className="ghost small" onClick={list.reload}>Reload</button>
      </>}>
      <Loading state={list} />
      <ErrorBox error={st.error} />
      {list.data && <Table rows={list.data.content} empty="No notification." columns={[
        { label: "When", render: (n) => fmt(n.createdAt) },
        { label: "", render: (n) => <><strong>{n.title}</strong> {!n.read && <Badge tone="warn">new</Badge>}<br /><span className="muted">{n.message}</span></> },
        { label: "", render: (n) => !n.read && <button className="ghost small" onClick={() => read(n)}>Mark read</button> },
      ]} />}
    </Panel>
  );
}

function Audit() {
  const [page, setPage] = useState(0);
  const list = useLoad(() => get(`/audit?page=${page}&size=15`), [page]);
  return (
    <Panel title="Audit trail" actions={<button className="ghost small" onClick={list.reload}>Reload</button>}>
      <Loading state={list} />
      {list.data && <>
        <Table rows={list.data.content} columns={[
          { label: "When", render: (a) => fmt(a.createdAt) }, { label: "Action", key: "action" },
          { label: "Target", render: (a) => `${a.targetType || ""} ${shortId(a.targetId)}` },
          { label: "Actor", render: (a) => <span className="mono">{shortId(a.actorUserId)}</span> }, { label: "Details", key: "details" },
        ]} />
        <div className="row" style={{ marginTop: 8 }}>
          <button className="ghost small" disabled={page === 0} onClick={() => setPage(page - 1)}>Previous</button>
          <span className="muted">page {list.data.page + 1} of {Math.max(1, list.data.totalPages)} ({list.data.totalElements} records)</span>
          <button className="ghost small" disabled={page + 1 >= list.data.totalPages} onClick={() => setPage(page + 1)}>Next</button>
        </div>
      </>}
    </Panel>
  );
}

export default function Inbox() {
  return <div className="grid cols-2"><Notifications /><Audit /></div>;
}
