import { describe, expect, it } from "vitest";
import type { Allocation } from "./api";
import { fitOf } from "./fit";

const allocation = (invoiceNumber: string, owedMinor: number, amountMinor: number): Allocation => ({
  invoiceId: invoiceNumber,
  invoiceNumber,
  customerName: "Bina Jaya",
  owedMinor,
  amountMinor,
});

describe("fitOf", () => {
  it("shows what a partial payment leaves owed", () => {
    const fit = fitOf(70_000, [allocation("INV-002", 120_000, 70_000)]);

    expect(fit).toMatchObject({ scaleMinor: 120_000, extraMinor: 0 });
    expect(fit.invoices[0]?.stillOwedMinor).toBe(50_000);
  });

  it("shows what an overpayment leaves over", () => {
    expect(fitOf(32_000, [allocation("INV-003", 30_000, 30_000)])).toMatchObject({
      scaleMinor: 32_000,
      extraMinor: 2_000,
    });
  });

  it("puts several invoices side by side", () => {
    const fit = fitOf(80_000, [allocation("INV-1", 50_000, 50_000), allocation("INV-2", 30_000, 30_000)]);

    expect(fit.invoices.map((invoice) => invoice.startMinor)).toEqual([0, 50_000]);
    expect(fit.scaleMinor).toBe(80_000);
  });
});
