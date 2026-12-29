CREATE TABLE payment_match (
    id                  uuid PRIMARY KEY DEFAULT uuidv7(),
    workspace_id        uuid NOT NULL,
    bank_transaction_id uuid NOT NULL,
    status              text NOT NULL,
    method              text NOT NULL,
    rule_code           smallint,
    confidence          text,
    reason              text NOT NULL,
    request_id          uuid,
    created_at          timestamptz NOT NULL DEFAULT now(),
    decided_by          uuid,
    decided_at          timestamptz,
    CONSTRAINT payment_match_workspace_key UNIQUE (workspace_id, id),
    CONSTRAINT payment_match_bank_transaction_fk FOREIGN KEY (workspace_id, bank_transaction_id) REFERENCES bank_transaction (workspace_id, id),
    CONSTRAINT payment_match_decided_by_fk FOREIGN KEY (workspace_id, decided_by) REFERENCES app_user (workspace_id, id),
    CONSTRAINT payment_match_request_key UNIQUE (workspace_id, request_id),
    CONSTRAINT payment_match_status_valid CHECK (status IN ('SUGGESTED', 'CONFIRMED', 'REJECTED', 'REVERSED', 'SUPERSEDED')),
    CONSTRAINT payment_match_method_valid CHECK (
        (method = 'RULE' AND rule_code IS NOT NULL AND confidence IS NOT NULL AND request_id IS NULL)
        OR (method = 'MANUAL' AND rule_code IS NULL AND confidence IS NULL AND request_id IS NOT NULL)),
    CONSTRAINT payment_match_rule_valid CHECK (rule_code BETWEEN 1 AND 4),
    CONSTRAINT payment_match_confidence_valid CHECK (confidence IN ('STRONG', 'LIKELY', 'POSSIBLE')),
    CONSTRAINT payment_match_decision_recorded CHECK (
        (status IN ('SUGGESTED', 'SUPERSEDED') AND decided_by IS NULL AND decided_at IS NULL)
        OR (status IN ('CONFIRMED', 'REJECTED', 'REVERSED') AND decided_by IS NOT NULL AND decided_at IS NOT NULL))
);

CREATE INDEX payment_match_bank_transaction_idx ON payment_match (bank_transaction_id);
CREATE INDEX payment_match_status_idx ON payment_match (workspace_id, status);

CREATE TABLE match_allocation (
    id               uuid PRIMARY KEY DEFAULT uuidv7(),
    workspace_id     uuid NOT NULL,
    payment_match_id uuid NOT NULL,
    invoice_id       uuid NOT NULL,
    amount_minor     bigint NOT NULL,
    CONSTRAINT match_allocation_payment_match_fk FOREIGN KEY (workspace_id, payment_match_id) REFERENCES payment_match (workspace_id, id) ON DELETE CASCADE,
    CONSTRAINT match_allocation_invoice_fk FOREIGN KEY (workspace_id, invoice_id) REFERENCES invoice (workspace_id, id),
    CONSTRAINT match_allocation_one_per_invoice UNIQUE (payment_match_id, invoice_id),
    CONSTRAINT match_allocation_amount_positive CHECK (amount_minor > 0)
);

CREATE INDEX match_allocation_invoice_idx ON match_allocation (invoice_id);

CREATE TABLE money_explanation (
    id                  uuid PRIMARY KEY DEFAULT uuidv7(),
    workspace_id        uuid NOT NULL,
    bank_transaction_id uuid NOT NULL,
    category            text NOT NULL,
    note                text NOT NULL,
    amount_minor        bigint NOT NULL,
    created_by          uuid NOT NULL,
    created_at          timestamptz NOT NULL DEFAULT now(),
    reversed_by         uuid,
    reversed_at         timestamptz,
    CONSTRAINT money_explanation_bank_transaction_fk FOREIGN KEY (workspace_id, bank_transaction_id) REFERENCES bank_transaction (workspace_id, id),
    CONSTRAINT money_explanation_created_by_fk FOREIGN KEY (workspace_id, created_by) REFERENCES app_user (workspace_id, id),
    CONSTRAINT money_explanation_reversed_by_fk FOREIGN KEY (workspace_id, reversed_by) REFERENCES app_user (workspace_id, id),
    CONSTRAINT money_explanation_category_valid CHECK (category IN ('CASH_SALE', 'OWNER_MONEY', 'CUSTOMER_CREDIT', 'OTHER')),
    CONSTRAINT money_explanation_note_not_blank CHECK (length(trim(note)) > 0),
    CONSTRAINT money_explanation_amount_positive CHECK (amount_minor > 0),
    CONSTRAINT money_explanation_reversal_complete CHECK ((reversed_by IS NULL) = (reversed_at IS NULL))
);

CREATE UNIQUE INDEX money_explanation_one_active ON money_explanation (bank_transaction_id) WHERE reversed_at IS NULL;
