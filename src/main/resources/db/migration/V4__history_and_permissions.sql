CREATE TABLE audit_event (
    id           uuid PRIMARY KEY DEFAULT uuidv7(),
    workspace_id uuid NOT NULL REFERENCES workspace (id),
    actor_id     uuid,
    action       text NOT NULL,
    entity_type  text NOT NULL,
    entity_id    uuid NOT NULL,
    details      jsonb NOT NULL DEFAULT '{}',
    occurred_at  timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT audit_event_actor_fk FOREIGN KEY (workspace_id, actor_id) REFERENCES app_user (workspace_id, id)
);

CREATE INDEX audit_event_newest_idx ON audit_event (workspace_id, occurred_at DESC);

-- Created here only if the environment has not already created it.
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'paymatch_app') THEN
        CREATE ROLE paymatch_app NOLOGIN;
    END IF;
END
$$;

GRANT USAGE ON SCHEMA public TO paymatch_app;
GRANT SELECT, INSERT, UPDATE ON workspace, app_user, import_batch TO paymatch_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON invoice, bank_transaction, payment_match, match_allocation, money_explanation TO paymatch_app;
-- History can be added to and read, never changed.
GRANT SELECT, INSERT ON audit_event TO paymatch_app;
