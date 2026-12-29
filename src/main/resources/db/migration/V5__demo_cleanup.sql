-- Created here only if the environment has not already created it.
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'paymatch_cleanup') THEN
        CREATE ROLE paymatch_cleanup NOLOGIN;
    END IF;
END
$$;

CREATE INDEX workspace_expires_at_idx ON workspace (expires_at) WHERE is_demo;

-- Runs with the owner's permissions, so the cleanup role needs no access to any table.
-- It can delete expired demos and nothing else.
CREATE FUNCTION delete_expired_demos() RETURNS integer
LANGUAGE plpgsql SECURITY DEFINER SET search_path = public, pg_temp AS $$
DECLARE
    expired uuid[];
BEGIN
    -- The lock makes any request still using one of these workspaces finish first.
    SELECT array_agg(id) INTO expired
    FROM (SELECT id FROM workspace WHERE is_demo AND expires_at < now() ORDER BY id FOR UPDATE) AS locked;

    DELETE FROM audit_event WHERE workspace_id = ANY (expired);
    DELETE FROM money_explanation WHERE workspace_id = ANY (expired);
    DELETE FROM payment_match WHERE workspace_id = ANY (expired);
    DELETE FROM invoice WHERE workspace_id = ANY (expired);
    DELETE FROM bank_transaction WHERE workspace_id = ANY (expired);
    DELETE FROM import_batch WHERE workspace_id = ANY (expired);
    DELETE FROM app_user WHERE workspace_id = ANY (expired);
    DELETE FROM workspace WHERE id = ANY (expired);
    RETURN coalesce(array_length(expired, 1), 0);
END
$$;

REVOKE EXECUTE ON FUNCTION delete_expired_demos() FROM PUBLIC;
GRANT USAGE ON SCHEMA public TO paymatch_cleanup;
GRANT EXECUTE ON FUNCTION delete_expired_demos() TO paymatch_cleanup;
