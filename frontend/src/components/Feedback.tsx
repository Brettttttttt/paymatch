import type { ReactNode } from "react";
import { ApiError } from "../api";

export function Problem({ error }: { error: Error | null }) {
  if (!error) return null;
  const rows = error instanceof ApiError ? error.rowErrors : [];
  return (
    <div className="problem" role="alert">
      <p>{error.message}</p>
      {rows.length > 0 && (
        <ul>
          {rows.map((row, index) => (
            <li key={index}>
              Row {row.row}: {row.message}
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}

export function Empty({ title, children }: { title: string; children?: ReactNode }) {
  return (
    <div className="empty">
      <h2>{title}</h2>
      {children}
    </div>
  );
}

export function Pager({ page, hasMore, onChange }: { page: number; hasMore: boolean; onChange: (page: number) => void }) {
  if (page === 0 && !hasMore) return null;
  return (
    <nav className="pager" aria-label="Pages">
      <button type="button" className="quiet" disabled={page === 0} onClick={() => onChange(page - 1)}>
        Previous
      </button>
      <span>Page {page + 1}</span>
      <button type="button" className="quiet" disabled={!hasMore} onClick={() => onChange(page + 1)}>
        Next
      </button>
    </nav>
  );
}
