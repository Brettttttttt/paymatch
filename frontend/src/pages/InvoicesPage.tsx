import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { useDeferredValue, useState } from "react";
import { useSearchParams } from "react-router";
import { api, type Invoice } from "../api";
import { Empty, Pager, Problem } from "../components/Feedback";
import { formatDay } from "../dates";
import { formatMoney } from "../money";
import { useAction } from "../useAction";
import { statusNames } from "../words";

const filters = { ALL: "All", ...statusNames };

export function InvoicesPage() {
  // The filter and the search are part of the address, so a reload or a shared link shows the same list.
  const [address, setAddress] = useSearchParams();
  const asked = address.get("status") ?? "ALL";
  const filter = asked in filters ? asked : "ALL";
  const [search, setSearch] = useState(address.get("search") ?? "");
  const [page, setPage] = useState(0);
  const term = useDeferredValue(search);
  const invoices = useQuery({
    queryKey: ["invoices", filter, term, page],
    queryFn: () => api.invoices(filter, term, page),
    placeholderData: keepPreviousData,
  });

  function show(name: "status" | "search", value: string) {
    setPage(0);
    setAddress(
      (current) => {
        if (value === "" || value === "ALL") current.delete(name);
        else current.set(name, value);
        return current;
      },
      { replace: true },
    );
  }

  return (
    <>
      <h1>Invoices</h1>
      <div className="filters">
        <fieldset>
          <legend className="hidden">Show</legend>
          {Object.entries(filters).map(([value, name]) => (
            <label key={value}>
              <input
                type="radio"
                name="status"
                checked={filter === value}
                onChange={() => show("status", value)}
              />
              <span>{name}</span>
            </label>
          ))}
        </fieldset>
        <label className="search">
          <span className="hidden">Search by number or customer</span>
          <input
            type="search"
            name="search"
            autoComplete="off"
            placeholder="INV-005 or Rimba…"
            value={search}
            onChange={(event) => {
              setSearch(event.target.value);
              show("search", event.target.value);
            }}
          />
        </label>
      </div>
      <Problem error={invoices.error} />
      {invoices.data?.items.length === 0 && (
        <Empty title="No invoices here">
          <p>{filter === "ALL" && !term ? "Import your invoices to see them." : "Try another filter or search."}</p>
        </Empty>
      )}
      <ul className="rows invoices">
        {invoices.data?.items.map((invoice) => <InvoiceItem key={invoice.id} invoice={invoice} />)}
      </ul>
      <Pager page={page} hasMore={invoices.data?.hasMore ?? false} onChange={setPage} />
    </>
  );
}

function InvoiceItem({ invoice }: { invoice: Invoice }) {
  const [voiding, setVoiding] = useState(false);
  const [reason, setReason] = useState("");
  const voidInvoice = useAction(
    () => api.voidInvoice(invoice.id, reason),
    () => setVoiding(false),
  );

  return (
    <li className={invoice.status === "VOIDED" ? "faded" : undefined}>
      <div>
        <span className="tag">{invoice.number}</span>
        <strong>{invoice.customerName}</strong>
      </div>
      <div className="invoice-money">
        <span>
          <strong>{formatMoney(invoice.amountMinor)}</strong>
          {invoice.status === "PARTLY_PAID" && ` ${formatMoney(invoice.owedMinor)} still owed`}
        </span>
        {invoice.status !== "VOIDED" && (
          <span className="paid-line" aria-hidden="true">
            <span style={{ transform: `scaleX(${invoice.paidMinor / invoice.amountMinor})` }} />
          </span>
        )}
      </div>
      <div>
        <strong>{statusNames[invoice.status]}</strong>
        <span>{invoice.voidReason ?? `Due ${formatDay(invoice.dueDate)}`}</span>
      </div>
      {invoice.status === "OPEN" && !voiding ? (
        <button type="button" className="quiet" onClick={() => setVoiding(true)}>
          Void<span className="hidden"> {invoice.number}</span>
        </button>
      ) : (
        <span />
      )}
      {voiding && (
        <form
          className="inline-form"
          onSubmit={(event) => {
            event.preventDefault();
            voidInvoice.mutate(undefined);
          }}
        >
          <p>A voided invoice no longer counts as owed. This cannot be reversed.</p>
          <label>
            Why is {invoice.number} wrong?
            <input name="reason" autoComplete="off" required autoFocus maxLength={500} value={reason} onChange={(event) => setReason(event.target.value)} />
          </label>
          <Problem error={voidInvoice.error} />
          <div className="actions">
            <button type="submit" disabled={voidInvoice.isPending}>
              Void invoice
            </button>
            <button type="button" className="quiet" onClick={() => setVoiding(false)}>
              Cancel
            </button>
          </div>
        </form>
      )}
    </li>
  );
}
