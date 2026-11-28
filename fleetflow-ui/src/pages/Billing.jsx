import { useState } from "react";
import { get, num, patch, post, qs } from "../api.js";
import { Badge, ErrorBox, Field, Loading, Panel, Table, useAction, useForm, useLoad } from "../ui.jsx";

const tone = (s) => (s === "PAID" ? "ok" : s === "PARTIALLY_PAID" ? "warn" : "bad");

function Row({ inv, onSaved }) {
  const [status, setStatus] = useState(inv.paymentStatus);
  const [paid, setPaid] = useState("");
  const [run, st] = useAction();
  const save = () => run(async () => { await patch(`/invoices/${inv.id}/payment-status`, { paymentStatus: status, paidAmount: num(paid) }); onSaved(); });
  return (
    <span className="row">
      <select value={status} onChange={(e) => setStatus(e.target.value)}>{["UNPAID", "PARTIALLY_PAID", "PAID"].map((s) => <option key={s}>{s}</option>)}</select>
      {status === "PARTIALLY_PAID" && <input style={{ width: 90 }} type="number" step="0.01" placeholder="paid" value={paid} onChange={(e) => setPaid(e.target.value)} />}
      <button className="ghost small" disabled={st.busy || status === inv.paymentStatus && status !== "PARTIALLY_PAID"} onClick={save}>Save</button>
      {st.error && <span className="muted" title={st.error.message}>error</span>}
    </span>
  );
}

export default function Billing() {
  const [filter, setFilter] = useState("");
  const list = useLoad(() => get(`/invoices${qs({ paymentStatus: filter, size: 100 })}`), [filter]);
  const delivered = useLoad(() => get("/shipments?status=DELIVERED&size=100"), []);
  const [run, st] = useAction();
  const [f, bind, setF] = useForm({ shipmentId: "", amount: "", currency: "DZD", dueDate: "" });
  const create = (e) => {
    e.preventDefault();
    run(async () => {
      await post("/invoices", { shipmentId: f.shipmentId, amount: num(f.amount), currency: f.currency, dueDate: f.dueDate || undefined });
      setF({ ...f, shipmentId: "", amount: "" }); list.reload();
    });
  };
  return (
    <div className="grid">
      <Panel title="Issue an invoice">
        <p className="muted">Only delivered shipments can be invoiced, and only once.</p>
        <form className="form" onSubmit={create}>
          <Field label="Delivered shipment">
            <select {...bind("shipmentId")} required>
              <option value="">Choose...</option>
              {delivered.data && delivered.data.content.map((s) => <option key={s.id} value={s.id}>{s.reference} - {s.cargoDescription}</option>)}
            </select>
          </Field>
          <Field label="Amount"><input type="number" step="0.01" {...bind("amount")} required /></Field>
          <Field label="Currency"><input maxLength={3} {...bind("currency")} required /></Field>
          <Field label="Due date" hint="Default: 30 days"><input type="date" {...bind("dueDate")} /></Field>
          <button disabled={st.busy}>Issue invoice</button>
        </form>
        <ErrorBox error={st.error} />
      </Panel>
      <Panel title="Invoices" actions={
        <select value={filter} onChange={(e) => setFilter(e.target.value)}>
          <option value="">All</option>{["UNPAID", "PARTIALLY_PAID", "PAID"].map((s) => <option key={s}>{s}</option>)}
        </select>}>
        <Loading state={list} />
        {list.data && <Table rows={list.data.content} empty="No invoice yet." columns={[
          { label: "Number", key: "invoiceNumber" },
          { label: "Amount", render: (i) => `${i.amount} ${i.currency}` },
          { label: "Paid", key: "paidAmount" }, { label: "Due", key: "dueDate" },
          { label: "Status", render: (i) => <Badge tone={tone(i.paymentStatus)}>{i.paymentStatus}</Badge> },
          { label: "Update payment", render: (i) => <Row key={i.id + i.paymentStatus} inv={i} onSaved={list.reload} /> },
        ]} />}
      </Panel>
    </div>
  );
}
