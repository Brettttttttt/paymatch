CREATE TABLE workspace (
    id         uuid PRIMARY KEY DEFAULT uuidv7(),
    name       text NOT NULL,
    is_demo    boolean NOT NULL DEFAULT false,
    expires_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT workspace_name_not_blank CHECK (length(trim(name)) > 0),
    CONSTRAINT workspace_only_demos_expire CHECK (is_demo = (expires_at IS NOT NULL))
);

CREATE TABLE app_user (
    id            uuid PRIMARY KEY DEFAULT uuidv7(),
    workspace_id  uuid NOT NULL REFERENCES workspace (id),
    email         text,
    password_hash text,
    created_at    timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT app_user_workspace_key UNIQUE (workspace_id, id),
    CONSTRAINT app_user_email_with_password CHECK ((email IS NULL) = (password_hash IS NULL))
);

CREATE UNIQUE INDEX app_user_email_key ON app_user (lower(email));
