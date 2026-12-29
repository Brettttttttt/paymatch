import type { Allocation } from "./api";
import type { Sen } from "./money";

export type InvoiceBar = Allocation & {
  /** Where the bar starts, so several invoices sit side by side under one payment. */
  startMinor: Sen;
  stillOwedMinor: Sen;
};
export type Fit = { scaleMinor: Sen; paymentMinor: Sen; extraMinor: Sen; invoices: InvoiceBar[] };

/** Places a payment and its invoices on one scale, so that a gap or an excess is visible. */
export function fitOf(paymentMinor: Sen, allocations: Allocation[]): Fit {
  let start = 0;
  const invoices = allocations.map((allocation) => {
    const bar = {
      ...allocation,
      startMinor: start,
      stillOwedMinor: allocation.owedMinor - allocation.amountMinor,
    };
    start += allocation.owedMinor;
    return bar;
  });
  const used = allocations.reduce((sum, allocation) => sum + allocation.amountMinor, 0);
  return { scaleMinor: Math.max(paymentMinor, start), paymentMinor, extraMinor: paymentMinor - used, invoices };
}
