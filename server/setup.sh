#!/bin/bash
# Prepares the server. It is safe to run again, for example after changing a file in this folder.
# Usage: sudo setup.sh <site address> <image> <public key used for releases>
source "$(dirname "${BASH_SOURCE[0]}")/common.sh"
site="${1:?site address}" image="${2:?image}" deploy_key="${3:?public key}"
home="$(pwd)"

if [[ ! -f .env ]]; then
    # The passwords are made here and never leave the server.
    (umask 077; cat >.env <<ENV
OWNER_PASSWORD=$(openssl rand -hex 24)
WEB_PASSWORD=$(openssl rand -hex 24)
JANITOR_PASSWORD=$(openssl rand -hex 24)
ENV
    )
fi
sed -i '/^SITE_ADDRESS=/d; /^IMAGE=/d' .env
printf 'SITE_ADDRESS=%s\nIMAGE=%s\n' "$site" "$image" >>.env
touch version.env
chown -R root:root "$home"
chmod 755 "$home" ./*.sh
chmod 600 .env

# The release key can do one thing: run deploy.sh.
id paymatch-deploy >/dev/null 2>&1 || useradd --system --create-home --shell /bin/bash paymatch-deploy
install -d -m 700 -o paymatch-deploy -g paymatch-deploy ~paymatch-deploy/.ssh
echo "restrict,command=\"sudo $home/deploy.sh \\\"\$SSH_ORIGINAL_COMMAND\\\"\" $deploy_key" \
    >~paymatch-deploy/.ssh/authorized_keys
chown paymatch-deploy:paymatch-deploy ~paymatch-deploy/.ssh/authorized_keys
chmod 600 ~paymatch-deploy/.ssh/authorized_keys
echo "paymatch-deploy ALL=(root) NOPASSWD: $home/deploy.sh" >/etc/sudoers.d/paymatch-deploy
chmod 440 /etc/sudoers.d/paymatch-deploy
visudo -cq

echo "17 19 * * * root $home/backup.sh >>/var/log/paymatch-backup.log 2>&1" >/etc/cron.d/paymatch-backup

if grep -q '^VERSION=.' version.env; then
    compose up -d --wait
    compose exec -T caddy caddy reload --config /etc/caddy/Caddyfile
fi
say "The server is ready"
