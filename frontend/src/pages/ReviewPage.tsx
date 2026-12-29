import { useQuery } from "@tanstack/react-query";
import { useEffect, useState } from "react";
import { Link } from "react-router";
import { api, type Payment, type Suggestion } from "../api";
import { DemoGuide } from "../components/DemoGuide";
import { ExplainForm } from "../components/ExplainForm";
import { Empty, Pager, Problem } from "../components/Feedback";
import { FitBars } from "../components/FitBars";
import { ManualMatchForm } from "../components/ManualMatchForm";
import { formatDay } from "../dates";
import { formatMoney } from "../money";
import { useAction } from "../useAction";
import { confidenceNames } from "../words";

type Notice = { text: string; matchId?: string };

const NOTICE_MILLISECONDS = 10_000;

export function ReviewPage({ demo }: { demo: boolean }) {
  const [page, setPage] = useState(0);
  const [notice, setNotice] = useState<Notice | null>(null);
  // The same decision can still be reversed on the History screen after the message has gone.
  useEffect(() => {
    if (!notice) return;
    const timer = setTimeout(() => setNotice(null), NOTICE_MILLISECONDS);
    return () => clearTimeout(timer);
  }, [notice]);
  const payments = useQuery({ queryKey: ["payments", page], queryFn: () => api.paymentsToReview(page) });
  const approveStrong = useAction(api.approveStrong, ({ confirmed }) =>
    setNotice({ text: `Approved ${confirmed} strong ${confirmed === 1 ? "match" : "matches"}.` }),
  );
  const undo = useAction(api.reverseMatch, () => setNotice({ text: "Reversed. The payment is back in the list." }));

  const items = payments.data?.items ?? [];
  const hasStrong = items.some((payment) => payment.suggestions.some(({ confidence }) => confidence === "STRONG"));
  return (
    <>
      <div className="heading">
        <h1>Review</h1>
        {hasStrong && (
          <button
            type="button"
            className="second"
            disabled={approveStrong.isPending}
            onClick={() => approveStrong.mutate(undefined)}
          >
            Approve all strong matches
          </button>
        )}
      </div>
      {demo && <DemoGuide />}
      <Problem error={payments.error ?? approveStrong.error ?? undo.error} />
      {payments.data && items.length === 0 && (
        <Empty title={page === 0 ? "Every payment is accounted for" : "No more payments on this page"}>
          <p>
            <Link to="/overview">See the overview</Link> or <Link to="/import">import another bank statement</Link>.
          </p>
        </Empty>
      )}
      <ul className="payments">
        {items.map((payment) => (
          <PaymentItem key={payment.id} payment={payment} onDone={setNotice} />
        ))}
      </ul>
      <Pager page={page} hasMore={payments.data?.hasMore ?? false} onChange={setPage} />
      <div className="notice" role="status">
        {notice && (
          <p>
            {notice.text}
            {notice.matchId && (
              <button type="button" disabled={undo.isPending} onClick={() => undo.mutate(notice.matchId!)}>
                Reverse
              </button>
            )}
            <button type="button" aria-label="Close this message" onClick={() => setNotice(null)}>
              ×
            </button>
          </p>
        )}
      </div>
    </>
  );
}

function PaymentItem({ payment, onDone }: { payment: Payment; onDone: (notice: Notice) => void }) {
  const [form, setForm] = useState<"match" | "explain" | null>(null);
  const partlyUsed = payment.leftMinor < payment.amountMinor;

  function finish(text: string, matchId?: string) {
    setForm(null);
    onDone({ text, matchId });
  }

  return (
    <li className="payment">
      <div className="payment-facts">
        <h2>{formatMoney(payment.leftMinor)}</h2>
        {partlyUsed && <p>left of {formatMoney(payment.amountMinor)}</p>}
        <p>
          <strong>{payment.description}</strong>
          {payment.reference && `, reference ${payment.reference}`}
        </p>
        <p>{formatDay(payment.bookedOn)}</p>
      </div>
      <div className="payment-matches">
        {payment.suggestions.length === 0 && !form && (
          <p>
            {partlyUsed ? "Nothing suggests where the rest belongs." : "No invoice fits this payment."} Match it by hand,
            or explain where it came from.
          </p>
        )}
        {payment.suggestions.length > 1 && (
          <p>{payment.suggestions.length} invoices could fit. Approve the right one.</p>
        )}
        {payment.suggestions.map((suggestion) => (
          <SuggestionItem key={suggestion.matchId} payment={payment} suggestion={suggestion} onDone={finish} />
        ))}
        {form === "match" && <ManualMatchForm payment={payment} onDone={finish} onCancel={() => setForm(null)} />}
        {form === "explain" && <ExplainForm payment={payment} onDone={finish} onCancel={() => setForm(null)} />}
        {!form && (
          <div className="actions other">
            <button type="button" className="quiet" onClick={() => setForm("match")}>
              Match by hand
            </button>
            <button type="button" className="quiet" onClick={() => setForm("explain")}>
              Explain this money
            </button>
          </div>
        )}
      </div>
    </li>
  );
}

function SuggestionItem({
  payment,
  suggestion,
  onDone,
}: {
  payment: Payment;
  suggestion: Suggestion;
  onDone: (text: string, matchId?: string) => void;
}) {
  const invoices = suggestion.allocations.map((allocation) => allocation.invoiceNumber).join(", ");
  const amount = suggestion.allocations.reduce((sum, allocation) => sum + allocation.amountMinor, 0);
  const approve = useAction(api.approve, () =>
    onDone(`Approved. ${formatMoney(amount)} matched to ${invoices}.`, suggestion.matchId),
  );
  const reject = useAction(api.reject, () => onDone(`Rejected. ${invoices} will not be suggested for this payment again.`));
  const busy = approve.isPending || reject.isPending;

  return (
    <section className="suggestion" aria-label={`${confidenceNames[suggestion.confidence]}: ${invoices}`}>
      <p>
        <strong>{confidenceNames[suggestion.confidence]}.</strong> {suggestion.reason}.
      </p>
      <FitBars paymentMinor={payment.leftMinor} allocations={suggestion.allocations} />
      <Problem error={approve.error ?? reject.error} />
      <div className="actions">
        <button type="button" disabled={busy} onClick={() => approve.mutate(suggestion.matchId)}>
          Approve <span className="hidden">{invoices}</span>
        </button>
        <button type="button" className="second" disabled={busy} onClick={() => reject.mutate(suggestion.matchId)}>
          Reject <span className="hidden">{invoices}</span>
        </button>
      </div>
    </section>
  );
}
