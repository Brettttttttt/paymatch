# 7. One small server, with releases that can fail safely

**Chosen:** one fixed-price Lightsail server running Caddy, the app, and PostgreSQL with Docker Compose.

**Rejected:** ECS with RDS and a load balancer. It costs several times more each month and mainly helps with traffic PayMatch does not have. Version 2 builds it with Terraform to compare the two, then removes it.

**Cost:** one server is one point of failure. If it stops, the site is down until it is back.

**Releases:**

- An image is named after its commit, so it is always clear which code is running.
- GitHub's SSH key can run one script, and the script accepts nothing except a commit ID. A stolen key cannot open a shell on the server.
- The database is backed up before every release.
- The new version must answer its health check, or the previous version is started again.
- During the switch, Caddy holds each request until the new version is ready. Visitors wait a few seconds instead of seeing an error. They are logged out, because sessions live in memory.

**Going back has one rule.** The previous code must still work with the new tables. A migration may add columns in one release, but may only remove the old ones in a later release.

**The limits need the visitor's real address.** Behind Caddy, every request seems to come from Caddy, so all visitors would have shared one limit of 5 demos an hour. The app now reads the address that Caddy passes on, and Caddy ignores any address a visitor makes up.

**Everything above is rehearsed on every push.** `server/test.sh` starts the live setup, releases a version that cannot start, and restores a backup, including a damaged one.
