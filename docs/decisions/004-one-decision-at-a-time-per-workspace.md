# 4. Decisions in one workspace happen one at a time

**Problem:** two people can confirm different payments for the same invoice at the same moment.

**Chosen:** every change first locks its workspace row with `SELECT ... FOR UPDATE`, then reads the current amounts. The second request waits, sees that the invoice is already paid, and is refused.

**What happens without the lock:** the tests were run with it removed. Two payments of RM500 were both confirmed for one RM500 invoice. Both requests read "RM0 paid" and both saved "RM500 paid", so the database limit on overpaying was never broken. Only the books check noticed, because the confirmed matches added up to RM1,000.

**Rejected:**

- Locking each invoice and payment separately. It lets more work happen at once, but locks taken in a different order can block each other forever.
- Version numbers on each row (optimistic locking). It also works, but users would see "please try again" errors.

**Cost:** two people in the same business wait for each other, usually for a fraction of a second. Different businesses never do.

**Repeating a decision is safe.** Confirming a confirmed match returns the same answer and changes nothing. A manual match carries a request ID from the browser, so a double click creates one match.

**The change and its history are saved together.** If any part fails, all of it is undone.

**Suggestions are refreshed after every decision,** so they always reflect the current amounts.

**Hibernate is used for decisions and plain SQL for bulk work.** A decision changes a few related records, which suits objects with rules. An import adds thousands of rows, which suits batches.

**Known limit:** approving 10,000 strong matches in one go took about 14 seconds on a laptop. 500 took about 1 second, which is enough for a small business.
