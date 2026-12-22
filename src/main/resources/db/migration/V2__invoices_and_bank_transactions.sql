CREATE TABLE import_batch (
    id           uuid PRIMARY KEY DEFAULT uuidv7(),
    workspace_id uuid NOT NULL REFERENCES workspace (id),
    type         text NOT NULL,
    filename     text NOT NULL,
    rows_added   integer NOT NULL,
    rows_skipped integer NOT NULL,
    created_by   uuid NOT NULL,
    created_at   timestamptz NOT NULL DEFAULT now(),
    undone_by    uuid,
    undone_at    timestamptz,
    CONSTRAINT import_batch_workspace_key UNIQUE (workspace_id, id),
    CONSTRAINT import_batch_created_by_fk FOREIGN KEY (workspace_id, created_by) REFERENCES app_user (workspace_id, id),
    CONSTRAINT import_batch_undone_by_fk FOREIGN KEY (workspace_id, undone_by) REFERENCES app_user (workspace_id, id),
    CONSTRAINT import_batch_type_valid CHECK (type IN ('INVOICES', 'BANK_TRANSACTIONS')),
    CONSTRAINT import_batch_counts_valid CHECK (rows_added >= 0 AND rows_skipped >= 0),
    CONSTRAINT import_batch_undo_complete CHECK ((undone_by IS NULL) = (undone_at IS NULL))
);

CREATE TABLE invoice (
    id              uuid PRIMARY KEY DEFAULT uuidv7(),
    workspace_id    uuid NOT NULL,
    import_batch_id uuid NOT NULL,
    invoice_number  text NOT NULL,
    customer_name   text NOT NULL,
    issue_date      date NOT NULL,
    due_date        date NOT NULL,
    amount_minor    bigint NOT NULL,
    allocated_minor bigint NOT NULL DEFAULT 0,
    voided_at       timestamptz,
    void_reason     text,
    CONSTRAINT invoice_workspace_key UNIQUE (workspace_id, id),
    CONSTRAINT invoice_import_batch_fk FOREIGN KEY (workspace_id, import_batch_id) REFERENCES import_batch (workspace_id, id),
    CONSTRAINT invoice_amount_positive CHECK (amount_minor > 0),
    CONSTRAINT invoice_not_overpaid CHECK (allocated_minor BETWEEN 0 AND amount_minor),
    CONSTRAINT invoice_void_has_reason CHECK ((voided_at IS NULL) = (void_reason IS NULL)),
    CONSTRAINT invoice_void_only_unpaid CHECK (voided_at IS NULL OR allocated_minor = 0)
);

-- A voided invoice frees its number for the corrected one.
CREATE UNIQUE INDEX invoice_number_key ON invoice (workspace_id, invoice_number) WHERE voided_at IS NULL;
CREATE INDEX invoice_import_batch_idx ON invoice (import_batch_id);

CREATE TABLE bank_transaction (
    id              uuid PRIMARY KEY DEFAULT uuidv7(),
    workspace_id    uuid NOT NULL,
    import_batch_id uuid NOT NULL,
    booked_on       date NOT NULL,
    description     text NOT NULL,
    reference       text NOT NULL DEFAULT '',
    direction       text NOT NULL,
    amount_minor    bigint NOT NULL,
    allocated_minor bigint NOT NULL DEFAULT 0,
    explained_minor bigint NOT NULL DEFAULT 0,
    fingerprint     text NOT NULL,
    occurrence_no   integer NOT NULL,
    CONSTRAINT bank_transaction_workspace_key UNIQUE (workspace_id, id),
    CONSTRAINT bank_transaction_import_batch_fk FOREIGN KEY (workspace_id, import_batch_id) REFERENCES import_batch (workspace_id, id),
    CONSTRAINT bank_transaction_no_duplicates UNIQUE (workspace_id, fingerprint, occurrence_no),
    CONSTRAINT bank_transaction_direction_valid CHECK (direction IN ('IN', 'OUT')),
    CONSTRAINT bank_transaction_amount_positive CHECK (amount_minor > 0),
    CONSTRAINT bank_transaction_occurrence_valid CHECK (occurrence_no >= 1),
    CONSTRAINT bank_transaction_not_overused CHECK (
        allocated_minor >= 0 AND explained_minor >= 0 AND allocated_minor + explained_minor <= amount_minor),
    CONSTRAINT bank_transaction_only_incoming_used CHECK (
        direction = 'IN' OR (allocated_minor = 0 AND explained_minor = 0))
);

CREATE INDEX bank_transaction_import_batch_idx ON bank_transaction (import_batch_id);
CREATE INDEX bank_transaction_booked_on_idx ON bank_transaction (workspace_id, booked_on);
