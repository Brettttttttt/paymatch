#!/bin/bash
# Puts a backup back. The current database is renamed, never deleted, so this can be taken back.
# Usage: restore.sh backups/<file>.dump
source "$(dirname "${BASH_SOURCE[0]}")/common.sh"

file="${1:-}"
[[ -f "$file" ]] || { say "Give the path of a backup file"; exit 2; }
kept="paymatch_before_$(date -u +%Y%m%d%H%M%S)"

sql() {
    compose exec -T db psql -v ON_ERROR_STOP=1 -q -U paymatch_owner -d postgres -c "$1"
}

# The backup is loaded first, so a broken file changes nothing.
sql "DROP DATABASE IF EXISTS paymatch_restored"
sql "CREATE DATABASE paymatch_restored"
compose exec -T db pg_restore --exit-on-error -U paymatch_owner -d paymatch_restored <"$file"

compose stop app >/dev/null 2>&1
sql "ALTER DATABASE paymatch RENAME TO $kept"
sql "ALTER DATABASE paymatch_restored RENAME TO paymatch"
compose up -d --wait >/dev/null 2>&1
say "Restored $file. The database from before is kept as $kept"
