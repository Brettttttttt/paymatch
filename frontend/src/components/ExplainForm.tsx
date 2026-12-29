import { useState } from "react";
import { api, type Category, type Payment } from "../api";
import { categoryNames } from "../words";
import { formatMoney } from "../money";
import { useAction } from "../useAction";
import { Problem } from "./Feedback";

/** Records why money that belongs to no invoice arrived. */
export function ExplainForm({
  payment,
  onDone,
  onCancel,
}: {
  payment: Payment;
  onDone: (message: string) => void;
  onCancel: () => void;
}) {
  const [category, setCategory] = useState<Category>("CASH_SALE");
  const [note, setNote] = useState("");
  const explain = useAction(
    () => api.explain(payment.id, category, note),
    () => onDone(`Explained ${formatMoney(payment.leftMinor)} as ${categoryNames[category].toLowerCase()}.`),
  );

  return (
    <form
      className="inline-form"
      onSubmit={(event) => {
        event.preventDefault();
        explain.mutate(undefined);
      }}
    >
      <h3>Explain {formatMoney(payment.leftMinor)}</h3>
      <label>
        Where did it come from?
        <select name="category" value={category} onChange={(event) => setCategory(event.target.value as Category)}>
          {Object.entries(categoryNames).map(([value, name]) => (
            <option key={value} value={value}>
              {name}
            </option>
          ))}
        </select>
      </label>
      <label>
        Note
        <input name="note" autoComplete="off" placeholder="Paid for a walk-in order…" required maxLength={500} value={note} onChange={(event) => setNote(event.target.value)} />
      </label>
      <Problem error={explain.error} />
      <div className="actions">
        <button type="submit" disabled={explain.isPending}>
          Explain money
        </button>
        <button type="button" className="quiet" onClick={onCancel}>
          Cancel
        </button>
      </div>
    </form>
  );
}
