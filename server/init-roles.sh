#!/bin/sh
# Runs once, when the live database is first created.
set -eu
psql -v ON_ERROR_STOP=1 -v web="$WEB_PASSWORD" -v janitor="$JANITOR_PASSWORD" \
    -U "$POSTGRES_USER" -d "$POSTGRES_DB" <<'SQL'
CREATE ROLE paymatch_app NOLOGIN;
CREATE ROLE paymatch_cleanup NOLOGIN;
CREATE ROLE paymatch_web LOGIN PASSWORD :'web' IN ROLE paymatch_app;
CREATE ROLE paymatch_janitor LOGIN PASSWORD :'janitor' IN ROLE paymatch_cleanup;
SQL
