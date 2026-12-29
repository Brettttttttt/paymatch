import type { Allocation } from "../api";
import { fitOf } from "../fit";
import { formatMoney, type Sen } from "../money";

const percent = (part: Sen, whole: Sen) => `${(part / whole) * 100}%`;

/**
 * Lays a payment on top of the invoices it would pay, on one scale, with the exact amounts below.
 * When pressed, the payment goes down onto the invoices, the way writing goes through carbon paper.
 */
export function Fit({
  paymentMinor,
  allocations,
  pressed = false,
}: {
  paymentMinor: Sen;
  allocations: Allocation[];
  pressed?: boolean;
}) {
  const fit = fitOf(paymentMinor, allocations);
  const usedMinor = paymentMinor - fit.extraMinor;

  return (
    <div className="fit">
      <div className={pressed ? "fit-picture pressed" : "fit-picture"} aria-hidden="true">
        <div className="fit-line fit-payment">
          {usedMinor > 0 && (
            <span className="slab money" style={{ width: percent(usedMinor, fit.scaleMinor) }}>
              <b>{formatMoney(usedMinor)}</b>
            </span>
          )}
          {fit.extraMinor > 0 && (
            <span className="slab unexplained" style={{ width: percent(fit.extraMinor, fit.scaleMinor) }}>
              <b>{formatMoney(fit.extraMinor)}</b>
            </span>
          )}
        </div>
        <div className="fit-line">
          {fit.invoices.map((invoice) => (
            <span
              key={invoice.invoiceId}
              className="slab invoice"
              style={{ width: percent(invoice.owedMinor, fit.scaleMinor) }}
            >
              <span className="carbon" style={{ width: percent(invoice.amountMinor, invoice.owedMinor) }} />
              <b>{invoice.invoiceNumber}</b>
            </span>
          ))}
          {fit.invoices.length === 0 && <span className="slab nothing" />}
        </div>
      </div>
      {fit.invoices.length > 0 && (
        <ul className="fit-facts">
          {fit.invoices.map((invoice) => (
            <li key={invoice.invoiceId}>
              <span>
                <span className="tag">{invoice.invoiceNumber}</span> {invoice.customerName}
              </span>
              <span>{formatMoney(invoice.owedMinor)} owed</span>
              <strong>
                {invoice.stillOwedMinor > 0 ? `${formatMoney(invoice.stillOwedMinor)} still owed` : "Paid in full"}
              </strong>
            </li>
          ))}
          {fit.extraMinor > 0 && (
            <li>
              <span>Not needed by {fit.invoices.length === 1 ? "this invoice" : "these invoices"}</span>
              <strong className="left-over">{formatMoney(fit.extraMinor)} left over</strong>
            </li>
          )}
        </ul>
      )}
    </div>
  );
}
