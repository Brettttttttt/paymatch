import { useQuery } from "@tanstack/react-query";
import { Link } from "react-router";
import { api, type Totals } from "../api";
import { Empty, Problem } from "../components/Feedback";
import { MoneyLine, partsOf } from "../components/MoneyLine";
import { formatMoney } from "../money";
import { useAction } from "../useAction";

export function OverviewPage() {
  const totals = useQuery({ queryKey: ["overview"], queryFn: api.overview });
  const check = useAction(api.checkBooks);

  return (
    <>
      <h1>Overview</h1>
      <Problem error={totals.error} />
      {totals.data &&
        (totals.data.receivedMinor === 0 && totals.data.owedMinor === 0 ? (
          <Empty title="No invoices or payments yet">
            <p>
              <Link to="/import">Import your invoices and bank statement</Link> to see where your money came from.
            </p>
          </Empty>
        ) : (
          <Money totals={totals.data} />
        ))}
      <section className="check">
        <div>
          <h2>Check the books</h2>
          <p>
            Adds up every payment and invoice again from the original decisions, and compares the result with the totals
            above.
          </p>
        </div>
        <button type="button" className="second" disabled={check.isPending} onClick={() => check.mutate(undefined)}>
          Check the books
        </button>
        <Problem error={check.error} />
        {check.data &&
          (check.data.differences.length === 0 ? (
            <p className="outcome" role="status">
              <strong>The books agree.</strong> Every total matches its decisions.
            </p>
          ) : (
            <div className="problem" role="alert">
              <p>These records do not add up:</p>
              <ul>
                {check.data.differences.map((difference) => (
                  <li key={difference.record}>
                    {difference.record}: saved as {formatMoney(difference.storedMinor)}, but adds up to{" "}
                    {formatMoney(difference.recalculatedMinor)}
                  </li>
                ))}
              </ul>
            </div>
          ))}
      </section>
    </>
  );
}

function Money({ totals }: { totals: Totals }) {
  const unexplained = totals.unexplainedMinor > 0;
  return (
    <section className="money" aria-label="Money received">
      <p className="headline">
        {unexplained ? (
          <>
            <strong>{formatMoney(totals.unexplainedMinor)}</strong> of the {formatMoney(totals.receivedMinor)} you
            received is still unexplained.
          </>
        ) : (
          <>
            You know where all <strong>{formatMoney(totals.receivedMinor)}</strong> came from.
          </>
        )}
      </p>
      {unexplained && (
        <Link className="button" to="/review">
          Review payments
        </Link>
      )}
      <MoneyLine totals={totals} />
      <dl>
        {partsOf(totals).map(({ name, kind, amount }) => (
          <div key={name}>
            <dt>
              <i className={`swatch ${kind}`} aria-hidden="true" />
              {name}
            </dt>
            <dd>{formatMoney(amount)}</dd>
          </div>
        ))}
        <div className="owed">
          <dt>
            <i className="swatch invoice" aria-hidden="true" />
            Customers still owe
          </dt>
          <dd>{formatMoney(totals.owedMinor)}</dd>
        </div>
      </dl>
    </section>
  );
}
