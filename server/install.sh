#!/bin/bash
# Copies this folder to the server and prepares it. Run it from your own computer.
# Usage: server/install.sh <server address> <site address> <image> <release public key file>
set -euo pipefail
address="${1:?server address}" site="${2:?site address}" image="${3:?image}" key="$(cat "${4:?public key file}")"
cd "$(dirname "$0")"
tar -cf - compose.yaml Caddyfile common.sh deploy.sh backup.sh restore.sh setup.sh init-roles.sh |
    ssh "ubuntu@$address" "sudo tar -xf - -C /opt/paymatch"
ssh "ubuntu@$address" "sudo /opt/paymatch/setup.sh '$site' '$image' '$key'"
