import type { Category, HistoryEvent, InvoiceStatus, Suggestion } from "./api";
import { formatMoney } from "./money";

export const categoryNames: Record<Category, string> = {
  CASH_SALE: "Cash sale",
  OWNER_MONEY: "Owner's money",
  CUSTOMER_CREDIT: "Customer credit",
  OTHER: "Something else",
};

export const confidenceNames: Record<Suggestion["confidence"], string> = {
  STRONG: "Strong match",
  LIKELY: "Likely match",
  POSSIBLE: "Possible match",
};

export const statusNames: Record<InvoiceStatus, string> = {
  OPEN: "Open",
  PARTLY_PAID: "Partly paid",
  PAID: "Paid",
  VOIDED: "Voided",
};

/** Turns one history record into a title and a sentence. */
export function describe({ action, details }: HistoryEvent): { title: string; text: string } {
  const invoices = Object.entries(details.invoices ?? {})
    .map(([number, amount]) => `${formatMoney(amount)} to ${number}`)
    .join(", ");
  const match = `${details.payment}: ${invoices}`;
  const explanation = `${details.payment}: ${formatMoney(details.amountMinor ?? 0)}, ${
    details.category ? categoryNames[details.category].toLowerCase() : ""
  }. ${details.note}`;

  switch (action) {
    case "IMPORT_ADDED":
      return {
        title: "File imported",
        text: `${details.filename}: ${details.rowsAdded} added, ${details.rowsSkipped} skipped`,
      };
    case "IMPORT_UNDONE":
      return { title: "Import undone", text: details.filename ?? "" };
    case "MATCH_CONFIRMED":
      return { title: details.method === "MANUAL" ? "Matched by hand" : "Match approved", text: match };
    case "MATCH_REJECTED":
      return { title: "Match rejected", text: match };
    case "MATCH_REVERSED":
      return { title: "Match reversed", text: match };
    case "MONEY_EXPLAINED":
      return { title: "Money explained", text: explanation };
    case "EXPLANATION_REVERSED":
      return { title: "Explanation reversed", text: explanation };
    case "INVOICE_VOIDED":
      return { title: "Invoice voided", text: `${details.invoice}: ${details.reason}` };
    default:
      return { title: action, text: "" };
  }
}
