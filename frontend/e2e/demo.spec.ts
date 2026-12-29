import AxeBuilder from "@axe-core/playwright";
import { expect, test, type Page } from "@playwright/test";

const screens = ["Overview", "Import", "Review", "Invoices", "History"];

/** Opens a waiting payment from the list, and returns its sheet. */
async function open(page: Page, text: string) {
  await page.getByRole("navigation", { name: /payments/i }).getByRole("button", { name: text }).click();
  return page.getByRole("article");
}

/** The sample payment that belongs to each invoice. */
const waiting = { "INV-002": "RM700.00", "INV-003": "RM320.00", "INV-004": "RM250.00", "INV-006": "RM180.00" };

async function startDemo(page: Page) {
  await page.goto("/");
  await page.getByRole("button", { name: "Try the demo" }).click();
  await expect(page.getByRole("heading", { name: "Review", exact: true })).toBeVisible();
}

test("importing the same bank file twice changes no total", async ({ page }) => {
  await startDemo(page);

  await page.getByRole("button", { name: "Approve INV-001" }).click();
  await expect(page.getByText("Approved. RM500.00 matched to INV-001.")).toBeVisible();
  await page.getByRole("button", { name: "Import it again" }).click();

  await expect(page.getByText("0 rows added, 7 skipped")).toBeVisible();
  await expect(page.getByRole("row", { name: "Received RM2,040.00 RM2,040.00" })).toBeVisible();
  await expect(page.getByRole("row", { name: "Matched RM500.00 RM500.00" })).toBeVisible();
  await expect(page.getByText("Nothing was counted twice.")).toBeVisible();
});

test("every payment can be accounted for, and the books agree", async ({ page }) => {
  await startDemo(page);

  await page.getByRole("button", { name: "Approve all strong matches" }).click();
  for (const [invoice, amount] of Object.entries(waiting)) {
    await open(page, amount);
    await page.getByRole("button", { name: `Approve ${invoice}` }).click();
    await expect(page.getByRole("button", { name: `Approve ${invoice}` })).toBeHidden();
  }

  const cash = await open(page, "CASH DEPOSIT");
  await cash.getByRole("button", { name: "Match by hand" }).click();
  await cash.getByRole("checkbox", { name: "INV-005" }).check();
  await cash.getByRole("textbox", { name: "Amount for INV-005" }).fill("200");
  await expect(cash.getByText("only RM90.00 is left")).toBeVisible();
  await expect(cash.getByRole("button", { name: "Match by hand" })).toBeDisabled();
  await cash.getByRole("textbox", { name: "Amount for INV-005" }).fill("90");
  await cash.getByRole("button", { name: "Match by hand" }).click();
  await expect(page.getByRole("button", { name: "CASH DEPOSIT" })).toBeHidden();

  const extra = await open(page, "RM20.00")
  await expect(extra.getByText("left of RM320.00")).toBeVisible();
  await extra.getByRole("button", { name: "Explain this money" }).click();
  await extra.getByLabel("Where did it come from?").selectOption("Customer credit");
  await extra.getByLabel("Note").fill("Paid too much for INV-003");
  await extra.getByRole("button", { name: "Explain money" }).click();
  await expect(page.getByRole("heading", { name: "Every payment is accounted for" })).toBeVisible();

  await page.getByRole("link", { name: "Overview", exact: true }).click();
  await expect(page.getByRole("definition").filter({ hasText: /^RM2,020\.00$/ })).toBeVisible();
  await page.getByRole("button", { name: "Check the books" }).click();
  await expect(page.getByText("The books agree.")).toBeVisible();
});

test("a decision can be reversed, and both steps stay in the history", async ({ page }) => {
  await startDemo(page);
  await page.getByRole("button", { name: "Approve INV-001" }).click();
  await expect(page.getByText("Approved. RM500.00")).toBeVisible();

  await page.getByRole("link", { name: "History" }).click();
  await page.getByRole("button", { name: "Reverse", exact: true }).click();
  await page.getByRole("button", { name: "Reverse it" }).click();

  await expect(page.getByText("Match reversed")).toBeVisible();
  await expect(page.getByText("Match approved")).toBeVisible();
  await page.getByRole("link", { name: "Review" }).click();
  await expect(page.getByRole("button", { name: "Approve INV-001" })).toBeVisible();
});

test("a wrong invoice can be voided with a reason", async ({ page }) => {
  await startDemo(page);
  await page.getByRole("link", { name: "Invoices" }).click();
  await page.getByRole("button", { name: "Void INV-005" }).click();
  await page.getByLabel("Why is INV-005 wrong?").fill("Sent to the wrong customer");
  await page.getByRole("button", { name: "Void invoice" }).click();

  await page.getByText("Voided", { exact: true }).first().click();
  await expect(page.getByText("Sent to the wrong customer")).toBeVisible();
  await expect(page.getByRole("listitem").filter({ hasText: "INV-001" })).toHaveCount(0);
});

test("a list that loads during a change does not keep the old answer", async ({ page }) => {
  await startDemo(page);
  await page.getByRole("link", { name: "Invoices" }).click();
  await page.getByRole("button", { name: "Void INV-005" }).click();
  await page.getByLabel("Why is INV-005 wrong?").fill("Sent to the wrong customer");

  // The server answers the list first, then voids the invoice, and the old list arrives last.
  const listRead = Promise.withResolvers<void>();
  const voided = page.waitForResponse("**/void");
  await page.route("**/void", async (route) => {
    await listRead.promise;
    await route.continue();
  });
  await page.route("**/invoices?status=VOIDED*", async (route) => {
    const oldList = await route.fetch();
    listRead.resolve();
    await voided;
    await new Promise((done) => setTimeout(done, 200));
    await route.fulfill({ response: oldList }).catch(() => undefined);
  }, { times: 1 });
  await page.getByRole("button", { name: "Void invoice" }).click();
  await page.getByText("Voided", { exact: true }).first().click();

  await expect(page.getByText("Sent to the wrong customer")).toBeVisible();
});

test("a login that has ended leads back to the welcome screen", async ({ page, context }) => {
  await startDemo(page);
  await context.clearCookies({ name: "paymatch_session" });

  await page.getByRole("link", { name: "Invoices" }).click();

  await expect(page.getByRole("button", { name: "Try the demo" })).toBeVisible();
});

for (const { name, viewport } of [
  { name: "a laptop", viewport: { width: 1280, height: 800 } },
  { name: "a phone", viewport: { width: 360, height: 740 } },
]) {
  test(`every screen fits and is accessible on ${name}`, async ({ page }) => {
    await page.setViewportSize(viewport);
    const problems: string[] = [];
    page.on("console", (message) => message.type() === "error" && problems.push(message.text()));
    await page.goto("/");
    await expect(page.getByRole("button", { name: "Try the demo" })).toBeVisible();
    await checkScreen(page);
    await startDemo(page);

    for (const screen of screens) {
      await page.getByRole("link", { name: screen, exact: true }).click();
      await page.reload();
      await expect(page.getByRole("heading", { name: screen, exact: true })).toBeVisible();
      await page.waitForLoadState("networkidle");
      await checkScreen(page);
    }
    expect(problems).toEqual([]);
  });
}

async function checkScreen(page: Page) {
  const { violations } = await new AxeBuilder({ page }).analyze();
  expect(violations.map(({ id, nodes }) => `${page.url()} ${id}: ${nodes[0]?.html}`)).toEqual([]);
  expect(await page.evaluate(() => document.documentElement.scrollWidth - window.innerWidth)).toBeLessThanOrEqual(0);
}
