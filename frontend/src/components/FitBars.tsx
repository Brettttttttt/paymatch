import type { Allocation } from "../api";
import { fitOf } from "../fit";
import { formatMoney, type Sen } from "../money";

/** Draws a payment above the invoices it would pay, on the same scale. */
export function FitBars({ paymentMinor, allocations }: { paymentMinor: Sen; allocations: Allocation[] }) {
  const fit = fitOf(paymentMinor, allocations);
  const share = (amount: Sen) => `${(amount / fit.scaleMinor) * 100}%`;

  return (
    <div className="fit">
      <div className="fit-row">
        <span className="fit-label">
          Payment <strong>{formatMoney(paymentMinor)}</strong>
        </span>
        <span className="fit-track">
          <span className="bar paid" style={{ width: share(paymentMinor - fit.extraMinor) }} />
          {fit.extraMinor > 0 && <span className="bar extra" style={{ width: share(fit.extraMinor) }} />}
        </span>
        {fit.extraMinor > 0 && <span className="fit-note extra-text">{formatMoney(fit.extraMinor)} left over</span>}
      </div>
      {fit.invoices.map((invoice) => (
        <div className="fit-row" key={invoice.invoiceId}>
          <span className="fit-label">
            {invoice.invoiceNumber} <strong>{formatMoney(invoice.owedMinor)}</strong>
            <span className="fit-customer">{invoice.customerName}</span>
          </span>
          <span className="fit-track">
            <span className="space" style={{ width: share(invoice.startMinor) }} />
            <span className="bar covered" style={{ width: share(invoice.amountMinor) }} />
            {invoice.stillOwedMinor > 0 && (
              <span className="bar gap" style={{ width: share(invoice.stillOwedMinor) }} />
            )}
          </span>
          <span className="fit-note">
            {invoice.stillOwedMinor > 0 ? `${formatMoney(invoice.stillOwedMinor)} still owed` : "Pays it in full"}
          </span>
        </div>
      ))}
    </div>
  );
}
