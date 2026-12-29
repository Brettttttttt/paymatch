import type { Totals } from "../api";
import { formatMoney } from "../money";

export const partsOf = (totals: Totals) => [
  { name: "Matched", kind: "money", amount: totals.matchedMinor },
  { name: "Explained", kind: "explained", amount: totals.explainedMinor },
  { name: "Unexplained", kind: "unexplained", amount: totals.unexplainedMinor },
];

/** All money received as one line. Yellow is what nobody has explained yet. */
export function MoneyLine({ totals }: { totals: Totals }) {
  let start = 0;
  return (
    <div className="money-line" aria-hidden="true">
      {partsOf(totals).map(({ name, kind, amount }) => {
        const share = totals.receivedMinor > 0 ? amount / totals.receivedMinor : 0;
        const from = start;
        start += share;
        return <span key={name} className={kind} style={{ transform: `translateX(${from * 100}%) scaleX(${share})` }} />;
      })}
    </div>
  );
}

/** Stays on top of every screen, so that each decision is seen to count. */
export function MoneyStatus({ totals }: { totals: Totals }) {
  return (
    <section className="money-status" aria-label="Money received">
      <MoneyLine totals={totals} />
      <p>
        <span>
          <strong>{formatMoney(totals.receivedMinor)}</strong> received
        </span>
        {partsOf(totals).map(({ name, kind, amount }) => (
          <span key={name} className="money-part">
            <i className={`swatch ${kind}`} aria-hidden="true" />
            {name} <strong>{formatMoney(amount)}</strong>
          </span>
        ))}
      </p>
    </section>
  );
}
