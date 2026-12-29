import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { useDeferredValue, useState } from "react";
import { api, type Allocation, type Invoice, type Payment } from "../api";
import { formatMoney, parseMoney, toInput } from "../money";
import { useAction } from "../useAction";
import { Problem } from "./Feedback";
import { Fit } from "./Fit";

type Choice = { invoice: Invoice; text: string };

/** Lets a person choose the invoices themselves, and shows the fit before anything is saved. */
export function ManualMatchForm({
  payment,
  onDone,
  onCancel,
}: {
  payment: Payment;
  onDone: (message: string, matchId: string) => void;
  onCancel: () => void;
}) {
  // One ID for this form, so that a double click or a retry cannot save the match twice.
  const [requestId] = useState(() => crypto.randomUUID());
  const [search, setSearch] = useState("");
  const [choices, setChoices] = useState<Choice[]>([]);
  const term = useDeferredValue(search);
  const found = useQuery({
    queryKey: ["invoices", "OWED", term, 0],
    queryFn: () => api.invoices("OWED", term, 0),
    placeholderData: keepPreviousData,
  });

  const allocations: Allocation[] = choices.flatMap(({ invoice, text }) => {
    const amountMinor = parseMoney(text);
    return amountMinor === null || amountMinor === 0
      ? []
      : [
          {
            invoiceId: invoice.id,
            invoiceNumber: invoice.number,
            customerName: invoice.customerName,
            owedMinor: invoice.owedMinor,
            amountMinor,
          },
        ];
  });
  const used = allocations.reduce((sum, allocation) => sum + allocation.amountMinor, 0);
  const warning =
    allocations.length < choices.length
      ? "Enter an amount above zero for each invoice, such as 120.50."
      : used > payment.leftMinor
        ? `These amounts add up to ${formatMoney(used)}, but only ${formatMoney(payment.leftMinor)} is left.`
        : (allocations
            .filter((allocation) => allocation.amountMinor > allocation.owedMinor)
            .map((allocation) => `${allocation.invoiceNumber} is only owed ${formatMoney(allocation.owedMinor)}.`)[0] ??
          null);

  const match = useAction(
    () =>
      api.matchByHand(
        requestId,
        payment.id,
        Object.fromEntries(allocations.map(({ invoiceId, amountMinor }) => [invoiceId, amountMinor])),
      ),
    ({ matchId }) =>
      onDone(`Matched ${formatMoney(used)} to ${allocations.map((a) => a.invoiceNumber).join(", ")}.`, matchId),
  );

  function toggle(invoice: Invoice) {
    setChoices((current) =>
      current.some((choice) => choice.invoice.id === invoice.id)
        ? current.filter((choice) => choice.invoice.id !== invoice.id)
        : [
            ...current,
            { invoice, text: toInput(Math.min(invoice.owedMinor, Math.max(payment.leftMinor - used, 0))) },
          ],
    );
  }

  // A chosen invoice stays visible when a new search no longer finds it.
  const results = found.data?.items ?? [];
  const resultIds = new Set(results.map((invoice) => invoice.id));
  const options = [...choices.map((choice) => choice.invoice).filter(({ id }) => !resultIds.has(id)), ...results];

  return (
    <form
      className="inline-form"
      onSubmit={(event) => {
        event.preventDefault();
        if (!warning && allocations.length > 0) match.mutate(undefined);
      }}
    >
      <h3>Match {formatMoney(payment.leftMinor)} by hand</h3>
      <label>
        Find an unpaid invoice
        <input
          type="search"
          name="search"
          autoComplete="off"
          placeholder="INV-005 or Rimba…"
          value={search}
          onChange={(event) => setSearch(event.target.value)}
        />
      </label>
      <Problem error={found.error} />
      <ul className="picker">
        {options.map((invoice) => {
          const choice = choices.find((entry) => entry.invoice.id === invoice.id);
          return (
            <li key={invoice.id}>
              <label className="pick">
                <input type="checkbox" checked={choice !== undefined} onChange={() => toggle(invoice)} />
                <span>
                  <span className="tag">{invoice.number}</span> {invoice.customerName}
                  <small>{formatMoney(invoice.owedMinor)} owed</small>
                </span>
              </label>
              {choice && (
                <label className="amount">
                  <span className="hidden">Amount for {invoice.number} in ringgit</span>
                  <span aria-hidden="true">RM</span>
                  <input
                    name={`amount-${invoice.number}`}
                    autoComplete="off"
                    inputMode="decimal"
                    value={choice.text}
                    onChange={(event) =>
                      setChoices((current) =>
                        current.map((entry) =>
                          entry.invoice.id === invoice.id ? { ...entry, text: event.target.value } : entry,
                        ),
                      )
                    }
                  />
                </label>
              )}
            </li>
          );
        })}
      </ul>
      {found.data && options.length === 0 && <p>No unpaid invoice fits that search.</p>}
      {found.data?.hasMore && <p>Only the first 50 are shown. Search to find another.</p>}
      {allocations.length > 0 && !warning && <Fit paymentMinor={payment.leftMinor} allocations={allocations} />}
      {warning && (
        <p className="warning" role="alert">
          {warning}
        </p>
      )}
      <Problem error={match.error} />
      <div className="actions">
        <button type="submit" disabled={match.isPending || allocations.length === 0 || warning !== null}>
          Match by hand
        </button>
        <button type="button" className="quiet" onClick={onCancel}>
          Cancel
        </button>
      </div>
    </form>
  );
}
