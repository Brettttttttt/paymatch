import { useQuery } from "@tanstack/react-query";
import { useRef, useState } from "react";
import { api, type ImportRecord, type ImportResult } from "../api";
import { ConfirmButton } from "../components/ConfirmButton";
import { Empty, Pager, Problem } from "../components/Feedback";
import { ImportOutcome } from "../components/ImportOutcome";
import { formatMoment } from "../dates";
import { useAction } from "../useAction";

export function ImportPage({ demo }: { demo: boolean }) {
  return (
    <>
      <h1>Import</h1>
      <p className="intro">
        Import a file as often as you like. PayMatch skips every row it already has, so no money is counted twice.
      </p>
      {demo ? (
        <DemoImport />
      ) : (
        <div className="uploads">
          <Upload title="Invoices" columns="invoice_number, customer_name, issue_date, due_date, amount" send={api.importInvoices} />
          <Upload
            title="Bank statement"
            columns="date, description, reference, money_in, money_out"
            send={api.importBankFile}
          />
        </div>
      )}
      <PastImports />
    </>
  );
}

function DemoImport() {
  const importAgain = useAction(api.importSampleAgain);
  return (
    <section className="sheet">
      <h2>Import the bank statement again</h2>
      <p>The demo uses sample files only, so that nobody uploads a real bank statement here.</p>
      <button type="button" disabled={importAgain.isPending} onClick={() => importAgain.mutate(undefined)}>
        Import the sample bank file again
      </button>
      <Problem error={importAgain.error} />
      {importAgain.data && <ImportOutcome result={importAgain.data} />}
    </section>
  );
}

function Upload({
  title,
  columns,
  send,
}: {
  title: string;
  columns: string;
  send: (file: File) => Promise<ImportResult>;
}) {
  const input = useRef<HTMLInputElement>(null);
  const [file, setFile] = useState<File | null>(null);
  const upload = useAction(send, () => {
    setFile(null);
    if (input.current) input.current.value = "";
  });
  return (
    <form
      className="sheet"
      onSubmit={(event) => {
        event.preventDefault();
        if (file) upload.mutate(file);
      }}
    >
      <h2>{title}</h2>
      <p>
        A CSV file with these columns: <span className="columns">{columns}</span>. Dates look like 2027-01-31.
      </p>
      <label>
        Choose or drop the {title.toLowerCase()} file
        <input
          name="file"
          ref={input}
          type="file"
          accept=".csv,text/csv"
          onChange={(event) => {
            setFile(event.target.files?.[0] ?? null);
            upload.reset();
          }}
        />
      </label>
      <button type="submit" disabled={!file || upload.isPending}>
        {upload.isPending ? "Importing…" : `Import ${title.toLowerCase()}`}
      </button>
      <Problem error={upload.error} />
      {upload.data && <ImportOutcome result={upload.data} />}
    </form>
  );
}

function PastImports() {
  const [page, setPage] = useState(0);
  const imports = useQuery({ queryKey: ["imports", page], queryFn: () => api.imports(page) });
  const undo = useAction((record: ImportRecord) => api.undoImport(record.id));
  return (
    <section>
      <h2>Past imports</h2>
      <Problem error={imports.error ?? undo.error} />
      {imports.data?.items.length === 0 && page === 0 && (
        <Empty title="Nothing imported yet">
          <p>Import your invoices first, then your bank statement.</p>
        </Empty>
      )}
      <ul className="rows">
        {imports.data?.items.map((record) => (
          <li key={record.id} className={record.undoneAt ? "faded" : undefined}>
            <div>
              <strong>{record.filename}</strong>
              <span>
                {record.type === "INVOICES" ? "Invoices" : "Bank statement"}, {formatMoment(record.createdAt)}
              </span>
            </div>
            <span>
              {record.rowsAdded} added, {record.rowsSkipped} skipped
            </span>
            {record.undoneAt ? (
              <span>Undone</span>
            ) : (
              <ConfirmButton
                label="Undo"
                question="Remove everything this file added?"
                confirmLabel="Undo import"
                busy={undo.isPending}
                onConfirm={() => undo.mutate(record)}
              />
            )}
          </li>
        ))}
      </ul>
      <Pager page={page} hasMore={imports.data?.hasMore ?? false} onChange={setPage} />
    </section>
  );
}
