# 2. A unique constraint stops duplicate bank rows

**Problem:** a bank CSV row has no ID, and people import the same statement twice.

**Chosen:** each row gets a fingerprint, which is a hash of its date, description, reference, direction, and amount. Identical rows in one file are numbered 1, 2, 3. The database allows each fingerprint and number once per workspace, and the import uses `INSERT ... ON CONFLICT DO NOTHING`. Importing a file again is therefore always safe, even if two people do it at once.

**Rejected:** checking for the row first and then inserting it. Two imports could both check before either one inserts.

**Known limit:** each statement must cover whole days. If one day is split across two files, a genuine identical payment could be skipped. The skipped rows are listed so that a person can notice.

**Undo deletes the rows.** If they were only hidden, the corrected file would look like a duplicate. The import record and the history stay.

**Invoice numbers are stored in capitals,** so `inv-001` and `INV-001` cannot become two invoices.

**One bad row rejects the whole file.** A half-imported file is harder to fix than one that was refused with a list of every problem.
