import type { Sen } from "./money";

export type Session = { workspaceName: string; demo: boolean; expiresAt: string | null };
export type Totals = {
  receivedMinor: Sen;
  matchedMinor: Sen;
  explainedMinor: Sen;
  unexplainedMinor: Sen;
  owedMinor: Sen;
};
export type Difference = { record: string; storedMinor: Sen; recalculatedMinor: Sen };
export type Allocation = {
  invoiceId: string;
  invoiceNumber: string;
  customerName: string;
  owedMinor: Sen;
  amountMinor: Sen;
};
export type Suggestion = {
  matchId: string;
  confidence: "STRONG" | "LIKELY" | "POSSIBLE";
  reason: string;
  allocations: Allocation[];
};
export type Payment = {
  id: string;
  bookedOn: string;
  description: string;
  reference: string;
  direction: "IN" | "OUT";
  amountMinor: Sen;
  matchedMinor: Sen;
  explainedMinor: Sen;
  leftMinor: Sen;
  suggestions: Suggestion[];
};
export type InvoiceStatus = "OPEN" | "PARTLY_PAID" | "PAID" | "VOIDED";
export type Invoice = {
  id: string;
  number: string;
  customerName: string;
  issueDate: string;
  dueDate: string;
  amountMinor: Sen;
  paidMinor: Sen;
  owedMinor: Sen;
  status: InvoiceStatus;
  voidReason: string | null;
};
export type ImportRecord = {
  id: string;
  type: "INVOICES" | "BANK_TRANSACTIONS";
  filename: string;
  rowsAdded: number;
  rowsSkipped: number;
  createdAt: string;
  undoneAt: string | null;
};
export type ImportResult = { importId: string; rowsAdded: number; skipped: { row: number; summary: string }[] };
export type HistoryEvent = {
  id: string;
  action: string;
  entityId: string;
  details: {
    filename?: string;
    rowsAdded?: number;
    rowsSkipped?: number;
    payment?: string;
    invoices?: Record<string, Sen>;
    method?: "RULE" | "MANUAL";
    category?: Category;
    note?: string;
    amountMinor?: Sen;
    invoice?: string;
    reason?: string;
  };
  occurredAt: string;
  actorEmail: string | null;
  reversible: boolean;
};
export type Category = "CASH_SALE" | "OWNER_MONEY" | "CUSTOMER_CREDIT" | "OTHER";
export type Page<T> = { items: T[]; hasMore: boolean };
export type RowError = { row: number; message: string };

export class ApiError extends Error {
  readonly status: number;
  readonly code: string;
  readonly rowErrors: RowError[];

  constructor(status: number, code: string, message: string, rowErrors: RowError[] = []) {
    super(message);
    this.status = status;
    this.code = code;
    this.rowErrors = rowErrors;
  }
}

function csrfToken(): string {
  const cookie = document.cookie.split("; ").find((entry) => entry.startsWith("XSRF-TOKEN="));
  return cookie ? decodeURIComponent(cookie.slice("XSRF-TOKEN=".length)) : "";
}

async function request<T>(method: "GET" | "POST", path: string, body?: unknown): Promise<T> {
  const headers: Record<string, string> = {};
  // Another website cannot read this cookie, so a request that carries it came from this page.
  if (method === "POST") headers["X-XSRF-TOKEN"] = csrfToken();
  let payload: BodyInit | undefined;
  if (body instanceof FormData) {
    payload = body;
  } else if (body !== undefined) {
    headers["Content-Type"] = "application/json";
    payload = JSON.stringify(body);
  }

  let response: Response;
  try {
    response = await fetch(path, { method, headers, body: payload });
  } catch {
    throw new ApiError(0, "OFFLINE", "PayMatch could not be reached. Check your connection and try again.");
  }
  const text = await response.text();
  if (response.ok) return (text ? JSON.parse(text) : null) as T;
  try {
    const error = JSON.parse(text);
    throw new ApiError(response.status, error.code, error.message, error.rowErrors);
  } catch (error) {
    if (error instanceof ApiError) throw error;
    throw new ApiError(response.status, "UNEXPECTED", "Something went wrong. Try again in a moment.");
  }
}

function fileForm(file: File): FormData {
  const form = new FormData();
  form.append("file", file);
  return form;
}

export const api = {
  session: () => request<Session | null>("GET", "/api/session"),
  login: (email: string, password: string) => request<Session>("POST", "/api/login", { email, password }),
  logout: () => request<null>("POST", "/api/logout"),
  startDemo: () => request<Session>("POST", "/api/demo"),
  importSampleAgain: () => request<ImportResult>("POST", "/api/demo/reimport"),

  overview: () => request<Totals>("GET", "/api/overview"),
  checkBooks: () => request<{ differences: Difference[] }>("POST", "/api/overview/check"),

  imports: (page: number) => request<Page<ImportRecord>>("GET", `/api/imports?page=${page}`),
  importInvoices: (file: File) => request<ImportResult>("POST", "/api/imports/invoices", fileForm(file)),
  importBankFile: (file: File) => request<ImportResult>("POST", "/api/imports/bank-transactions", fileForm(file)),
  undoImport: (id: string) => request<null>("POST", `/api/imports/${id}/undo`),

  paymentsToReview: (page: number) =>
    request<Page<Payment>>("GET", `/api/bank-transactions?status=NEEDS_REVIEW&page=${page}`),
  explain: (paymentId: string, category: Category, note: string) =>
    request<{ explanationId: string }>("POST", `/api/bank-transactions/${paymentId}/explain`, { category, note }),
  reverseExplanation: (id: string) => request<null>("POST", `/api/explanations/${id}/reverse`),

  findMatches: () => request<{ added: number }>("POST", "/api/matches/find"),
  approveStrong: () => request<{ confirmed: number }>("POST", "/api/matches/confirm-strong"),
  approve: (matchId: string) => request<{ matchId: string }>("POST", `/api/matches/${matchId}/confirm`),
  reject: (matchId: string) => request<{ matchId: string }>("POST", `/api/matches/${matchId}/reject`),
  reverseMatch: (matchId: string) => request<{ matchId: string }>("POST", `/api/matches/${matchId}/reverse`),
  matchByHand: (requestId: string, paymentId: string, amounts: Record<string, Sen>) =>
    request<{ matchId: string }>("POST", "/api/matches", { requestId, paymentId, amounts }),

  invoices: (status: string, search: string, page: number) =>
    request<Page<Invoice>>("GET", `/api/invoices?${new URLSearchParams({ status, search, page: String(page) })}`),
  voidInvoice: (id: string, reason: string) => request<null>("POST", `/api/invoices/${id}/void`, { reason }),

  history: (page: number) => request<Page<HistoryEvent>>("GET", `/api/history?page=${page}`),
};
