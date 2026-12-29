#!/bin/bash
# Rehearses the live setup on this computer: HTTPS, visitor limits, releases, going back, backup, and restore.
# Usage: server/test.sh <local image name>. It uses its own folder, containers, and ports.
set -euo pipefail
built="${1:?image to test}"
source_dir="$(cd "$(dirname "$0")" && pwd)"
work="$(mktemp -d)"
export COMPOSE_PROJECT_NAME=paymatch-rehearsal HTTP_PORT=18080 HTTPS_PORT=18443 WAIT_SECONDS=45
registry=paymatch-rehearsal-registry
good=1111111111111111111111111111111111111111
newer=2222222222222222222222222222222222222222
broken=3333333333333333333333333333333333333333
image=localhost:15000/paymatch

cp "$source_dir"/{compose.yaml,Caddyfile,*.sh} "$work"
cd "$work"
sed -i '/^name:/d' compose.yaml

clean_up() {
    docker compose --env-file .env --env-file version.env down -v >/dev/null 2>&1 || true
    docker rm -f "$registry" >/dev/null 2>&1 || true
    for tag in $good $newer $broken; do docker rmi "$image:$tag" >/dev/null 2>&1 || true; done
    rm -rf "$work"
}
trap clean_up EXIT

fail() { echo "FAILED: $*"; exit 1; }
passed() { echo "ok: $*"; }
site() { curl -sk --max-time 60 "https://localhost:$HTTPS_PORT$1" "${@:2}"; }
compose() { docker compose --env-file .env --env-file version.env "$@"; }
owner_sql() { compose exec -T db psql -U paymatch_owner -d paymatch -Atc "$1"; }

# Starts a demo the way a browser does, and prints the HTTP status.
start_demo() {
    local jar; jar="$(mktemp -p .)"
    site /api/session -c "$jar" -o /dev/null
    site /api/demo -b "$jar" -c "$jar" -X POST -o /dev/null -w '%{http_code}' \
        -H "X-XSRF-TOKEN: $(awk '/XSRF-TOKEN/ {print $7}' "$jar")" "$@"
    last_jar="$jar"
}

docker run -d --name "$registry" -p 127.0.0.1:15000:5000 registry:3 >/dev/null
printf 'FROM alpine:3\nENTRYPOINT ["false"]\n' | docker build -q -t "$image:$broken" - >/dev/null
docker tag "$built" "$image:$good"
printf 'FROM %s\nLABEL release=newer\n' "$built" | docker build -q -t "$image:$newer" - >/dev/null
for tag in $good $newer $broken; do
    docker push -q "$image:$tag" >/dev/null
    docker rmi "$image:$tag" >/dev/null
done
printf 'SITE_ADDRESS=localhost\nIMAGE=%s\nOWNER_PASSWORD=rehearsal-1\nWEB_PASSWORD=rehearsal-2\nJANITOR_PASSWORD=rehearsal-3\n' "$image" >.env
touch version.env

for bad in "" "latest" "$good; id" "../$good"; do
    ./deploy.sh "$bad" </dev/null >/dev/null && fail "released '$bad'"
done
passed "only a full commit ID can be released"

./deploy.sh $good </dev/null
for _ in $(seq 20); do site /actuator/health -o /dev/null -f && break; sleep 1; done
grep -q UP < <(site /actuator/health) || fail "health"
passed "the site answers over HTTPS"

headers="$(site / -D - -o page.html)"
grep -qi '^strict-transport-security' <<<"$headers" || fail "browsers are not told to stay on HTTPS"
grep -qi '^content-security-policy' <<<"$headers" || fail "content policy"
script="$(grep -o '/assets/[^"]*\.js' page.html | head -1)"
grep -qi 'cache-control: .*immutable' < <(site "$script" -D - -o /dev/null) || fail "scripts are not cached"
[[ "$(curl -s -o /dev/null -w '%{http_code}' "http://localhost:$HTTP_PORT/")" == 308 ]] || fail "no redirect to HTTPS"
passed "HTTP redirects to HTTPS, and the security headers are there"

[[ "$(start_demo)" == 200 ]] || fail "could not start a demo"
start_demo >/dev/null
grep -E 'paymatch_session' "$last_jar" | awk '$4 != "TRUE" {exit 1}' || fail "the session cookie works without HTTPS"
for _ in 3 4 5; do start_demo -H 'X-Forwarded-For: 203.0.113.9' >/dev/null; done
[[ "$(start_demo -H 'X-Forwarded-For: 203.0.113.77')" == 429 ]] || fail "a made-up address avoided the limit"
other="$(compose exec -T caddy sh -c '
    page=$(wget -S -q -O /dev/null --no-check-certificate https://localhost/api/session 2>&1)
    token=$(echo "$page" | sed -n "s/.*XSRF-TOKEN=\([^;]*\).*/\1/p" | head -1)
    wget -S -q -O /dev/null --no-check-certificate --post-data "" --header "Cookie: XSRF-TOKEN=$token" \
        --header "X-XSRF-TOKEN: $token" https://localhost/api/demo 2>&1' || true)"
grep -q ' 200' <<<"$other" || fail "one visitor used up the limit of another: $other"
passed "the demo limit counts each visitor, and cannot be avoided with a made-up address"

if compose exec -T app sh -c 'touch /app/x' 2>/dev/null; then fail "the app can change its own files"; fi
[[ "$(compose exec -T app id -u)" != 0 ]] || fail "the app runs as root"
[[ -z "$(compose port db 5432 2>/dev/null | grep -v ':0$' || true)" ]] || fail "the database can be reached from outside"
passed "the app is locked down, and the database is private"

before="$(owner_sql 'SELECT count(*) FROM workspace')"
statuses="$(mktemp -p .)"
(while [[ -e "$statuses" ]]; do site / -o /dev/null -w '%{http_code}\n' >>log.txt || echo 000 >>log.txt; sleep 0.5; done) &
watcher=$!
./deploy.sh $newer </dev/null
rm "$statuses"; wait $watcher || true
[[ "$(sort -u log.txt)" == 200 ]] || fail "visitors saw errors during a release: $(sort log.txt | uniq -c | tr '\n' ' ')"
[[ "$(owner_sql 'SELECT count(*) FROM workspace')" == "$before" ]] || fail "a release lost data"
passed "a release keeps the data, and visitors only wait ($(wc -l <log.txt | tr -d ' ') requests, no errors)"

./deploy.sh $broken </dev/null && fail "a broken version counted as released"
grep -q "$newer" version.env || fail "did not go back"
grep -q UP < <(site /actuator/health) || fail "the site is down after a broken release"
passed "a version that does not start is replaced by the previous one"

docker stop "$registry" >/dev/null
./deploy.sh $good </dev/null
grep -q "$good" version.env || fail "could not go back by hand"
passed "the previous version can be released again without the registry"

./backup.sh
backup="$(ls -1t backups/*.dump | head -1)"
owner_sql "DELETE FROM audit_event" >/dev/null
[[ "$(owner_sql 'SELECT count(*) FROM audit_event')" == 0 ]] || fail "could not prepare the restore check"
head -c 2000 "$backup" >backups/damaged.dump
./restore.sh backups/damaged.dump >/dev/null 2>&1 && fail "restored a damaged file"
[[ "$(owner_sql 'SELECT count(*) FROM audit_event')" == 0 ]] || fail "a damaged file changed the database"
./restore.sh "$backup"
[[ "$(owner_sql 'SELECT count(*) FROM audit_event')" -gt 0 ]] || fail "the restored database is empty"
for _ in $(seq 20); do site /actuator/health -o /dev/null -f && break; sleep 1; done
grep -q NOT_SIGNED_IN < <(site /api/overview -b "$last_jar") || fail "the site does not work after a restore"
passed "a backup can be restored, and a damaged one changes nothing"
echo "The rehearsal passed"
