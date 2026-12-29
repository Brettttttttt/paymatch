import { useState } from "react";
import type { Allocation } from "../api";
import { formatMoney, type Sen } from "../money";
import { Fit } from "./Fit";

type Case = {
  name: string;
  amountMinor: Sen;
  text: string;
  reason: string;
  outcome: string;
  allocations: Allocation[];
};

const invoice = (invoiceNumber: string, customerName: string, owedMinor: Sen, amountMinor: Sen): Allocation => ({
  invoiceId: invoiceNumber,
  invoiceNumber,
  customerName,
  owedMinor,
  amountMinor,
});

/** The same payments as the sample bank statement, with the reasons the app gives for them. */
const cases: Case[] = [
  {
    name: "Pays in full",
    amountMinor: 50_000,
    text: "TRANSFER, reference INV-001",
    reason: "Strong match. Names INV-001, and the amount equals what is owed.",
    outcome: "One click approves every match this clear.",
    allocations: [invoice("INV-001", "Kedai Aman", 50_000, 50_000)],
  },
  {
    name: "Pays a part",
    amountMinor: 70_000,
    text: "BINA JAYA, reference INV-002",
    reason: "Likely match. Names INV-002, but RM500.00 would still be owed.",
    outcome: "The invoice stays open for the RM500.00.",
    allocations: [invoice("INV-002", "Bina Jaya", 120_000, 70_000)],
  },
  {
    name: "Pays too much",
    amountMinor: 32_000,
    text: "TRANSFER, reference INV-003",
    reason: "Likely match. Names INV-003, but pays RM20.00 more than is owed.",
    outcome: "The RM20.00 stays in your list until you explain it.",
    allocations: [invoice("INV-003", "Kedai Aman", 30_000, 30_000)],
  },
  {
    name: "Fits no invoice",
    amountMinor: 9_000,
    text: "CASH DEPOSIT",
    reason: "No invoice fits this payment.",
    outcome: "Match it by hand, or note where the money came from.",
    allocations: [],
  },
];

export function Example() {
  const [chosenName, setChosenName] = useState("Pays a part");
  const chosen = cases.find(({ name }) => name === chosenName)!;
  return (
    <section className="example sheet" aria-label="Example payments">
      <fieldset className="choices">
        <legend>Choose a payment from the sample bank statement</legend>
        {cases.map((item) => (
          <label key={item.name}>
            <input type="radio" name="example" checked={item === chosen} onChange={() => setChosenName(item.name)} />
            <span>
              <strong>{formatMoney(item.amountMinor)}</strong>
              {item.name}
            </span>
          </label>
        ))}
      </fieldset>
      <div className="example-result" aria-live="polite">
        <p className="statement-line">{chosen.text}</p>
        <Fit key={chosen.name} paymentMinor={chosen.amountMinor} allocations={chosen.allocations} />
        <p>
          <strong>{chosen.reason}</strong> {chosen.outcome}
        </p>
      </div>
    </section>
  );
}
