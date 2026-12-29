import type { Totals } from "../api";
import { formatMoney } from "../money";

/** One band for all money received, split by what is known about it. */
export function MoneyBand({ totals }: { totals: Totals }) {
  const parts = [
    { name: "Matched", kind: "covered", amount: totals.matchedMinor },
    { name: "Explained", kind: "explained", amount: totals.explainedMinor },
    { name: "Unexplained", kind: "extra", amount: totals.unexplainedMinor },
  ];
  return (
    <section className="band" aria-label="Money received">
      <p className="band-total">
        <strong>{formatMoney(totals.receivedMinor)}</strong> received
      </p>
      <div className="band-track" aria-hidden="true">
        {parts.map(
          (part) =>
            part.amount > 0 && <span key={part.name} className={`bar ${part.kind}`} style={{ flexGrow: part.amount }} />,
        )}
      </div>
      <dl className="band-parts">
        {parts.map((part) => (
          <div key={part.name}>
            <dt>
              <span className={`swatch ${part.kind}`} aria-hidden="true" />
              {part.name}
            </dt>
            <dd>{formatMoney(part.amount)}</dd>
          </div>
        ))}
        <div className="owed">
          <dt>Customers still owe</dt>
          <dd>{formatMoney(totals.owedMinor)}</dd>
        </div>
      </dl>
    </section>
  );
}
