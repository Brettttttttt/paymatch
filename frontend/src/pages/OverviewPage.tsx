import { useQuery } from "@tanstack/react-query";
import { Link } from "react-router";
import { api } from "../api";
import { Empty, Problem } from "../components/Feedback";
import { MoneyBand } from "../components/MoneyBand";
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
          <>
            <MoneyBand totals={totals.data} />
            {totals.data.unexplainedMinor > 0 && (
              <p>
                <Link to="/review">Review {formatMoney(totals.data.unexplainedMinor)} of unexplained money</Link>
              </p>
            )}
          </>
        ))}
      <section className="check">
        <h2>Check the books</h2>
        <p>Adds up every payment and invoice again from the original decisions, and compares the result with the totals above.</p>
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
