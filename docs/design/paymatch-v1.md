# PayMatch version 1: scope and design

Date: 23 December 2026
Status: approved, updated with the design review decisions

## 1. What version 1 does

A small business uploads its invoices and its bank statement. PayMatch works out which payment belongs to which invoice, explains why, and lets a person approve or reject each match. It then shows what is still owed and which money nobody can explain.

**Version 1 is finished when** a stranger can open a public link, click "Try the demo", approve some matches, import the same bank file again, and see that no payment was counted twice.

### In scope

- Import invoices from CSV
- Import one bank account's statement from CSV
- Suggest matches using clear rules
- Approve, reject, reverse, or manually create a match
- Handle partial payments, overpayments, and one payment covering several invoices
- Explain money that belongs to no invoice, such as a cash sale
- Undo a wrong import, and void a wrong invoice
- Overview of money received, matched, explained, unexplained, and still owed
- History of every decision
- Demo workspace with sample data
- Automated tests and a live deployment

### Out of scope

| Left out | Comes in | Why it waits |
|---|---|---|
| Real bank CSV layouts (column mapping) | V2 | The matching must be right first |
| Stripe test payments, fees, refunds | V2 | Needs webhooks and a queue |
| Go service, SQS, Terraform, ECS, RDS | V2 | Nothing in V1 needs them |
| Crash, flood, and server-kill buttons; monitoring | V3 | Needs the V2 architecture |
| AI match suggestions | V4 | Needs V1's approved matches as test data |
| Several currencies or bank accounts, PDF import, team roles | Not planned | Little extra learning for the work |

## 2. Main decisions

| Decision | Choice | Alternative rejected |
|---|---|---|
| Matching | Fixed rules that state their reason | AI first: harder to test and explain, with nothing to measure it against yet |
| IDs | Time-ordered UUIDs created by PostgreSQL | Counting numbers: they reveal how many records exist |
| Structure | One Spring Boot application, split into modules | Microservices: more failure points with no V1 benefit |
| Approval | A person confirms every match; strong ones can be approved in bulk | Automatic approval: a wrong match would silently change the books |
| Money | Whole sen in a `BIGINT` (RM12.50 is 1250) | Decimals held as `double`: rounding errors |
| Frontend | React + TypeScript built with Vite, served by Spring Boot | Next.js: adds a second server, and a private dashboard gains little from it |
| Currency | MYR only | Multi-currency: exchange rates are a separate problem |

## 3. Architecture

Browser (React) → Spring Boot application → PostgreSQL

| Module | Job | Depends on |
|---|---|---|
| `identity` | Accounts, workspaces, and the workspace lock | none |
| `demo` | Demo creation and cleanup | `imports` |
| `imports` | Read and validate CSV files, skip duplicates, then start matching | `ledger`, `matching`, `audit` |
| `ledger` | Own invoices and bank transactions, and enforce amount limits | none |
| `matching` | Produce suggestions, handle decisions | `ledger`, `audit` |
| `audit` | Record who did what | none |
| `overview` | Totals and the books check | none |
| `api` | HTTP endpoints, login sessions, and error format | all of them |

Every module may also use `identity` for the current user and the workspace lock.

Tools: Java 25 LTS, Spring Boot 4.2, Spring Security, Spring Data JPA, Flyway, PostgreSQL 18, React, TypeScript, Vite. Libraries are added in the step that first needs them.

## 4. Import files

**Invoices:** `invoice_number, customer_name, issue_date, due_date, amount`

**Bank statement:** `date, description, reference, money_in, money_out`

- Dates are `YYYY-MM-DD`. Amounts are positive with at most two decimals.
- Each bank row has exactly one of `money_in` or `money_out`.
- Limits: 5 MB and 10,000 rows per file.
- One invalid row rejects the whole file. The user sees every bad row number and the reason.
- Invoice numbers are stored in capitals. The same number twice in one file is an error.
- Rows already imported are skipped and listed, not treated as errors.
- An invoice number that already exists with different details is an error, unless the existing invoice was voided.

### Recognising duplicate bank rows

A CSV row has no reliable ID. PayMatch builds a fingerprint from the date, description, reference, direction, and amount.

Two genuine payments can look identical, so each row also gets an occurrence number: the first identical row in a file is 1, the second is 2. Importing the file again produces the same numbers, so both rows are skipped.

**Known limit:** each statement must cover whole days. If one day is split across two files, a genuine identical payment could be skipped. The skipped-row list makes this visible.

### Fixing mistakes

**Undo an import:** allowed only while nothing from the file has a confirmed match or an active explanation. It deletes the file's rows and any matches or explanations that use them and are no longer active, including reversed ones. The import record stays, marked as undone, and so does the history. Deleting the rows matters, because hidden rows would make the corrected file look like a duplicate.

**Void an invoice:** allowed only while nothing is matched to it, and a reason is required. A voided invoice no longer counts as owed, and its number can be imported again.

## 5. Matching rules

Only incoming money that is neither fully matched nor explained is considered, against invoices that are not voided and still have an amount owed. For each transaction, the first rule that applies wins.

| Rule | Condition | Confidence |
|---|---|---|
| 1 | Invoice number(s) found, and the amount equals the total owed on them | Strong |
| 2 | Invoice number(s) found, but the amount differs | Likely |
| 3 | Customer name found, amount equal, and only one invoice fits | Likely |
| 4 | Amount equal only; every fitting invoice is listed as a separate suggestion | Possible |

- Invoice numbers must match as whole words, so `INV-1` does not match `INV-10`.
- Names are compared in capitals, without punctuation or "SDN BHD".
- Rules 3 and 4 only consider payments from 7 days before the issue date to 120 days after it.
- When rule 2 finds several invoices, the money goes to the earliest due date first.
- If more than 10 invoices fit rule 4, none are suggested and the payment is left for a manual match.
- Rejected combinations are not suggested again.
- Before building these rules, study real bank descriptions from a personal statement. That file stays on the laptop.
- Matching runs after each import, after each decision, and when the user clicks "Find matches".

## 6. Database

Every table below except `workspace` has a `workspace_id`. Foreign keys include it, so the database itself blocks links between two workspaces.

| Table | Main columns | Important constraints |
|---|---|---|
| `workspace` | `id`, `name`, `is_demo`, `expires_at` | |
| `app_user` | `id`, `email`, `password_hash` | `email` unique; both are empty for demo users |
| `import_batch` | `id`, `type`, `filename`, `rows_added`, `rows_skipped`, `created_by`, `created_at`, `undone_by`, `undone_at` | |
| `invoice` | `id`, `import_batch_id`, `invoice_number`, `customer_name`, `issue_date`, `due_date`, `amount_minor`, `allocated_minor`, `voided_at`, `void_reason` | Unique (`workspace_id`, `invoice_number`) among invoices that are not voided; `amount_minor` > 0; `allocated_minor` between 0 and `amount_minor` |
| `bank_transaction` | `id`, `import_batch_id`, `booked_on`, `description`, `reference`, `direction`, `amount_minor`, `allocated_minor`, `explained_minor`, `fingerprint`, `occurrence_no` | Unique (`workspace_id`, `fingerprint`, `occurrence_no`); allocated + explained never exceeds `amount_minor`; outgoing rows use neither |
| `payment_match` | `id`, `bank_transaction_id`, `status`, `method`, `rule_code`, `confidence`, `reason`, `request_id`, `decided_by`, `decided_at` | Unique (`workspace_id`, `request_id`) |
| `match_allocation` | `id`, `payment_match_id`, `invoice_id`, `amount_minor` | Unique (`payment_match_id`, `invoice_id`); `amount_minor` > 0 |
| `money_explanation` | `id`, `bank_transaction_id`, `category`, `note`, `amount_minor`, `created_by`, `created_at`, `reversed_by`, `reversed_at` | Only one active explanation per transaction; note is required |
| `audit_event` | `id`, `actor_id`, `action`, `entity_type`, `entity_id`, `details` (JSON), `occurred_at` | The application's database role can only insert and read |

A match has one bank transaction and one or more allocations. That covers one payment for several invoices, and several payments for one invoice.

**Explanation categories:** cash sale, owner's money, customer credit, or other. An explanation covers everything left on the payment, never part of it.

**Match statuses:** `SUGGESTED`, then `CONFIRMED`, `REJECTED`, or `SUPERSEDED`. A `CONFIRMED` match can become `REVERSED`. A confirmed match is never deleted, only reversed. Undoing an import can delete the others.

Whether an invoice is open, partly paid, or paid is calculated from its two amounts and not stored separately.

## 7. Keeping the money correct

These must always hold:

1. Matched plus explained money never exceeds the payment.
2. An invoice is never paid beyond its amount.
3. Money received = matched + explained + unexplained.
4. Each stored `allocated_minor` equals the sum of its confirmed allocations, and each `explained_minor` equals its active explanation.

**Confirming a match** happens in one database transaction:

1. Lock the workspace row.
2. If the match is already confirmed, return the same result and change nothing.
3. Check the amounts again, because the suggestion may be old.
4. Update the match, transaction, and invoices, then write the audit event.
5. Find matches again. Suggestions that no longer fit become `SUPERSEDED`, and updated ones replace them.

If any step fails, everything rolls back. Imports, undo, voiding, explanations, rejections, reversals, and bulk approvals take the same lock.

Explaining a payment also marks its open suggestions as `SUPERSEDED`. An explanation can be reversed, which makes the money unexplained again.

After a reversal, the same match can be suggested again. Rejecting it is what stops it from coming back.

Locking the workspace means decisions within one business happen one at a time. That is slower than locking individual rows, but it is simple, avoids deadlocks, and suits a small team. Different businesses do not block each other.

Manual matches carry a `request_id` from the browser, so a double click creates only one match.

The overview has a "Check the books" button that recalculates the last two guarantees above from the raw records and reports any difference.

## 8. Screens

1. **Welcome:** "Try the demo" and login
2. **Overview:** received, matched, explained, unexplained, still owed, and "Check the books"
3. **Import:** upload, result, skipped rows, errors, and undo
4. **Review:** payment on one side, suggested invoices and the reason on the other; approve, reject, match manually, or explain the money
5. **Invoices:** filter by open, partly paid, or paid, and void a wrong one
6. **History:** every decision, with reverse where allowed

"Try the demo" opens the Review screen with matches waiting and a short guide:

1. Approve a match.
2. Import the same bank file again.
3. See that the totals did not change.

## 9. API

| Method and path | Purpose |
|---|---|
| `POST /api/demo` | Create a demo workspace and log in |
| `POST /api/login`, `POST /api/logout`, `GET /api/session` | Session login; who is signed in |
| `POST /api/imports/invoices`, `POST /api/imports/bank-transactions` | Upload CSV |
| `GET /api/imports`, `POST /api/imports/{id}/undo` | List imports; undo one |
| `POST /api/demo/reimport` | Import the sample bank file again |
| `GET /api/overview`, `POST /api/overview/check` | Totals and books check |
| `GET /api/invoices`, `GET /api/bank-transactions` | Filtered, paged lists; each payment comes with its suggestions |
| `POST /api/invoices/{id}/void` | Void an invoice |
| `POST /api/bank-transactions/{id}/explain`, `POST /api/explanations/{id}/reverse` | Explain money; reverse it |
| `POST /api/matches/find` | Run matching |
| `POST /api/matches` | Create a manual match |
| `POST /api/matches/{id}/confirm`, `/reject`, `/reverse` | Decide |
| `POST /api/matches/confirm-strong` | Approve all strong suggestions |
| `GET /api/history` | Audit events |

Errors use one JSON format with a code, a readable message, and row errors where relevant. Invalid input returns 400, another workspace's record returns 404, and a decision that no longer fits returns 409.

## 10. Demo and security

- "Try the demo" creates a private workspace with the sample files already imported and matches suggested. It is deleted after 24 hours by a cleanup job with its own database role.
- Demo users cannot upload files, so nobody puts real bank data in a public demo.
- Limits: 5 demos per IP address per hour, and 200 active demos.
- Logins are limited to 10 attempts per email and address, and 100 per address, every 15 minutes.
- Public sign-up is closed. Accounts for trial users are created by hand.
- Trial users must use anonymized data in V1.
- The workspace always comes from the login session, never from the request.
- Passwords are hashed by Spring Security, CSRF protection stays on, and the site uses HTTPS.

## 11. Sample data and expected result

All names are invented. Dates are fixed so that every payment falls inside the window in section 5. This dataset powers the demo and is also the main end-to-end test.

| Invoice | Customer | Amount |
|---|---|---|
| INV-001 | Kedai Aman | RM500.00 |
| INV-002 | Bina Jaya | RM1,200.00 |
| INV-003 | Kedai Aman | RM300.00 |
| INV-004 | Mei Trading | RM250.00 |
| INV-005 | Rimba Studio | RM250.00 |
| INV-006 | Sinar Cafe | RM180.00 |

| Bank row | Amount | Expected suggestion |
|---|---|---|
| `INV-001` | RM500.00 in | Rule 1: paid in full |
| `BINA JAYA INV-002` | RM700.00 in | Rule 2: RM500.00 still owed |
| `INV-003` | RM320.00 in | Rule 2: RM20.00 overpaid |
| `SINAR CAFE TRANSFER` | RM180.00 in | Rule 3: paid in full |
| `TRANSFER` | RM250.00 in | Rule 4: INV-004 or INV-005 |
| `CASH DEPOSIT` | RM90.00 in | No match |
| `BANK FEE` | RM45.00 out | Ignored |

If the user picks INV-004 for the unclear transfer and approves the rest:

- Received: RM2,040.00
- Matched: RM1,930.00
- Unexplained: RM110.00 (RM20.00 overpaid + RM90.00 cash)
- Still owed: RM750.00 (RM500.00 on INV-002 + RM250.00 on INV-005)

If the user then explains the overpayment as customer credit and the cash deposit as a cash sale, explained becomes RM110.00 and unexplained becomes RM0.00.

Importing the bank file again must add 0 rows, skip 7, and leave every total unchanged.

## 12. Tests that matter most

- Each matching rule, including `INV-1` against `INV-10`
- The full sample dataset and its totals
- Importing the same file twice, and a file with two genuine identical payments
- Two people confirming different matches for the same invoice at the same moment
- Confirming one match 50 times at once changes the totals only once
- A failure halfway through confirmation leaves nothing changed
- Reversing a match restores the earlier amounts
- Undo is refused once anything from the file is confirmed or explained
- A corrected file imports cleanly after undo, and a corrected invoice after voiding
- One workspace cannot read or change another's data

Use JUnit for rules, Testcontainers with real PostgreSQL for database behaviour, and Playwright for one full demo journey.

## 13. Build order

| Step | Build | Done when | Be able to explain |
|---|---|---|---|
| 1 | Project setup, database tables, first test, GitHub Actions | Tests run on every push | What a migration is, and why money is stored in sen |
| 2 | CSV imports | The sample file imports twice with no duplicates | How a unique constraint makes a retry safe |
| 3 | Matching rules | Every sample suggestion is correct | Why rules came before AI |
| 4 | Confirm, reject, reverse, history | The 50-at-once test passes | Transactions, locks, and race conditions |
| 5 | Login and workspaces | The isolation tests pass | Sessions, CSRF, and data isolation |
| 6 | React screens | The demo journey works locally | How the frontend and API communicate |
| 7 | Docker and live deployment | A stranger can finish the demo from a public link | What happens between a push and a release |

V1 runs with Docker Compose on its own small, fixed-size AWS server, created only at step 7, with a budget alert. The alert only warns, but a fixed-size server keeps most of the cost predictable. V2 adds an ECS and RDS setup in Terraform. It is created, tested, recorded, and then destroyed, while the small server stays as the public link.

**If time runs short,** cut in this order: bulk approval, invoice filters, voiding, then manual matching. Never cut duplicate protection, the confirm transaction, the tests, or the live demo.

For each step, write a short note in `docs/decisions/`: what you chose, what you rejected, and what went wrong.

## 14. Where Go fits in version 2

A small Go service will receive Stripe webhooks. It verifies the signature, places the event on SQS, and replies quickly. The Java application reads the queue and remains the only service that writes to the PayMatch database.

SQS can deliver an event more than once, so Java will store each Stripe event ID under a unique constraint. This is the same idea as the duplicate protection in V1.
