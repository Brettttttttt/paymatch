import { describe, expect, it } from "vitest";
import { formatMoney, parseMoney, toInput } from "./money";

describe("money", () => {
  it("shows sen as ringgit", () => {
    expect(formatMoney(0)).toBe("RM0.00");
    expect(formatMoney(5)).toBe("RM0.05");
    expect(formatMoney(120_050)).toBe("RM1,200.50");
  });

  it("reads typed amounts exactly", () => {
    expect(parseMoney("12.5")).toBe(1250);
    expect(parseMoney(" 1,200.05 ")).toBe(120_005);
    // 1.15 * 100 is 114.99999999999999 as a floating-point number.
    expect(parseMoney("1.15")).toBe(115);
    expect(parseMoney("7")).toBe(700);
  });

  it("refuses anything that is not a plain amount", () => {
    for (const text of ["", "abc", "-5", "1.234", "1e3", "."]) expect(parseMoney(text)).toBeNull();
  });

  it("fills a box with an amount it can read back", () => {
    for (const sen of [1, 99, 100, 120_005]) expect(parseMoney(toInput(sen))).toBe(sen);
  });
});
