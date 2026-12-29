# shellcheck shell=bash
# Shared by the other scripts.
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")"

compose() {
    docker compose --env-file .env --env-file version.env "$@"
}

say() {
    echo "[paymatch] $*"
}
