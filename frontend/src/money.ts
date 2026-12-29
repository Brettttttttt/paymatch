/** Every amount is a whole number of sen, exactly as the server stores it. */
export type Sen = number;

export function formatMoney(sen: Sen): string {
  const ringgit = Math.floor(sen / 100).toLocaleString("en-MY");
  return `RM${ringgit}.${String(sen % 100).padStart(2, "0")}`;
}

/** Shows an amount the way a person would type it into a box. */
export function toInput(sen: Sen): string {
  return `${Math.floor(sen / 100)}.${String(sen % 100).padStart(2, "0")}`;
}

/** Reads a typed amount without decimals ever passing through a floating-point number. */
export function parseMoney(text: string): Sen | null {
  const match = /^(\d{1,10})(?:\.(\d{1,2}))?$/.exec(text.trim().replaceAll(",", ""));
  if (!match) return null;
  return Number(match[1]) * 100 + Number((match[2] ?? "").padEnd(2, "0"));
}
