import { useQuery, useQueryClient } from "@tanstack/react-query";
import { api, type ImportResult, type Totals } from "../api";
import { formatMoney } from "../money";
import { useAction } from "../useAction";
import { Problem } from "./Feedback";

type Proof = { result: ImportResult; before: Totals; after: Totals };

/** Walks a visitor through the main promise: importing the same file twice never counts money twice. */
export function DemoGuide() {
  const queries = useQueryClient();
  const totals = useQuery({ queryKey: ["overview"], queryFn: api.overview });
  // Kept outside the screen, so that it is still there after a look at another one.
  const { data: proof } = useQuery<Proof | null>({
    queryKey: ["session", "guide"],
    queryFn: () => null,
    staleTime: Infinity,
  });
  const importAgain = useAction(async () => {
    const before = await api.overview();
    const result = await api.importSampleAgain();
    const after = await api.overview();
    queries.setQueryData<Proof>(["session", "guide"], { result, before, after });
  });

  const approved = (totals.data?.matchedMinor ?? 0) > 0;
  return (
    <section className="guide" aria-label="Demo guide">
      <h2>See why a repeated file is safe</h2>
      <ol>
        <li className={approved ? "done" : undefined}>
          <strong>Approve a match.</strong>{" "}
          {approved ? `Done. ${formatMoney(totals.data?.matchedMinor ?? 0)} is matched.` : "The first payment below is a good start."}
        </li>
        <li className={proof ? "done" : undefined}>
          <strong>Import the same bank file again.</strong>{" "}
          {proof ? (
            `Done. ${proof.result.rowsAdded} rows added, ${proof.result.skipped.length} skipped.`
          ) : (
            <button type="button" disabled={!approved || importAgain.isPending} onClick={() => importAgain.mutate(undefined)}>
              Import it again
            </button>
          )}
          <Problem error={importAgain.error} />
        </li>
        <li className={proof ? "done" : undefined}>
          <strong>Compare the totals.</strong>
          {proof && <Comparison proof={proof} />}
        </li>
      </ol>
    </section>
  );
}

function Comparison({ proof: { before, after } }: { proof: Proof }) {
  const rows = [
    { name: "Received", before: before.receivedMinor, after: after.receivedMinor },
    { name: "Matched", before: before.matchedMinor, after: after.matchedMinor },
    { name: "Still owed", before: before.owedMinor, after: after.owedMinor },
  ];
  const same = rows.every((row) => row.before === row.after);
  return (
    <>
      <table className="compare">
        <thead>
          <tr>
            <th scope="col">Total</th>
            <th scope="col">Before</th>
            <th scope="col">After</th>
          </tr>
        </thead>
        <tbody>
          {rows.map((row) => (
            <tr key={row.name}>
              <th scope="row">{row.name}</th>
              <td>{formatMoney(row.before)}</td>
              <td>{formatMoney(row.after)}</td>
            </tr>
          ))}
        </tbody>
      </table>
      <p className="proof">{same ? "Nothing was counted twice." : "The totals changed while the file was importing."}</p>
    </>
  );
}
