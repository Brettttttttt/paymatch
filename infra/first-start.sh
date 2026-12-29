#!/bin/sh
# Runs once, when the server is created. Lightsail adds its own lines above, so this uses plain sh only.
set -eu
export DEBIAN_FRONTEND=noninteractive
apt-get update
apt-get install -y docker.io docker-compose-v2 unattended-upgrades
systemctl enable --now docker

# Java and PostgreSQL share 2 GB, so a short peak uses the disk instead of stopping one of them.
fallocate -l 2G /swapfile
chmod 600 /swapfile
mkswap /swapfile
swapon /swapfile
echo '/swapfile none swap sw 0 0' >>/etc/fstab

cat >/etc/ssh/sshd_config.d/10-paymatch.conf <<'SSH'
PasswordAuthentication no
PermitRootLogin no
SSH
# Ubuntu starts SSH when somebody connects, so it may not be running yet.
systemctl try-reload-or-restart ssh
install -d -m 755 /opt/paymatch
