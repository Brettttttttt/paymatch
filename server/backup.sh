#!/bin/bash
# Saves the database to backups/, checks that the file is readable, and keeps the newest 14.
source "$(dirname "${BASH_SOURCE[0]}")/common.sh"
umask 077
mkdir -p backups

file="backups/paymatch-$(date -u +%Y%m%dT%H%M%SZ).dump"
trap 'rm -f "$file.partial"' EXIT
compose exec -T db pg_dump -U paymatch_owner -d paymatch -Fc >"$file.partial"
compose exec -T db pg_restore --list <"$file.partial" >/dev/null
mv "$file.partial" "$file"

ls -1t backups/*.dump | tail -n +15 | while read -r old; do rm -f "$old"; done
say "Saved $file"
