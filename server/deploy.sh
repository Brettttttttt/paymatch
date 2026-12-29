#!/bin/bash
# Releases one version, and goes back to the previous one if it does not start.
# Usage: deploy.sh <full commit ID>, with an optional registry token on standard input.
source "$(dirname "${BASH_SOURCE[0]}")/common.sh"

new="${1:-}"
# This value arrives over the network, so nothing except a commit ID is accepted.
if [[ ! "$new" =~ ^[0-9a-f]{40}$ ]]; then
    say "Give the full commit ID of the version to release"
    exit 2
fi

exec 9>.deploy.lock
flock -n 9 || { say "Another release is running"; exit 1; }

source .env
wait_seconds="${WAIT_SECONDS:-150}"
previous="$(sed -n 's/^VERSION=//p' version.env 2>/dev/null || true)"

token=""
if [[ ! -t 0 ]]; then
    read -r -t 10 token || true
fi
if [[ -n "$token" ]]; then
    # The token goes in a folder that is deleted when the script ends.
    DOCKER_CONFIG="$(mktemp -d)"
    export DOCKER_CONFIG
    trap 'rm -rf "$DOCKER_CONFIG"' EXIT
    docker login "${IMAGE%%/*}" -u deploy --password-stdin <<<"$token" >/dev/null 2>&1
fi
# The previous version is still here, so going back works even when the registry does not.
if ! docker image inspect "$IMAGE:$new" >/dev/null 2>&1; then
    docker pull -q "$IMAGE:$new" >/dev/null
fi

if [[ -n "$previous" ]]; then
    ./backup.sh
fi

echo "VERSION=$new" >version.env
if compose up -d --wait --wait-timeout "$wait_seconds" >/dev/null 2>&1; then
    say "Released $new"
else
    # The reason stays on the server, because GitHub shows this output to everyone.
    compose logs --no-color --tail 200 app >last-failure.log 2>&1 || true
    if [[ -z "$previous" ]]; then
        say "The first release did not start. See last-failure.log on the server"
        exit 1
    fi
    say "Version $new did not start, going back to $previous"
    echo "VERSION=$previous" >version.env
    compose up -d --wait --wait-timeout "$wait_seconds" >/dev/null 2>&1
    say "Version $previous is running again. See last-failure.log on the server"
    exit 1
fi

# Keeps this version and the previous one, and removes older ones.
docker images "$IMAGE" --format '{{.Tag}}' | while read -r tag; do
    if [[ "$tag" != "$new" && "$tag" != "$previous" ]]; then
        docker rmi "$IMAGE:$tag" >/dev/null 2>&1 || true
    fi
done
