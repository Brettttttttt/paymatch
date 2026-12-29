import type { ImportResult } from "../api";

const rows = (count: number) => `${count} ${count === 1 ? "row" : "rows"}`;

export function ImportOutcome({ result }: { result: ImportResult }) {
  const skipped = result.skipped.length;
  return (
    <div className="outcome" role="status">
      <p>
        <strong>{rows(result.rowsAdded)} added.</strong>{" "}
        {skipped > 0 && `${rows(skipped)} skipped, because PayMatch already has them.`}
      </p>
      {skipped > 0 && (
        <details>
          <summary>Show the skipped rows</summary>
          <ul>
            {result.skipped.map((row) => (
              <li key={row.row}>
                Row {row.row}: {row.summary}
              </li>
            ))}
          </ul>
        </details>
      )}
    </div>
  );
}
