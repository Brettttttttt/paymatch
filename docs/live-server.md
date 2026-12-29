# Running the live server

## Create it

You need Terraform, the AWS CLI signed in to your account, and an SSH key.

1. Create `infra/terraform.tfvars`. Git ignores this file.

        admin_public_key = "ssh-ed25519 ..."
        alert_email      = "you@example.com"

2. Run `terraform init`, then `terraform plan`, in `infra`. Read the plan before running `terraform apply`. The server is charged from then on.
3. Point your domain at the address that Terraform prints.
4. Make a separate key for releases: `ssh-keygen -t ed25519 -N '' -f release-key`
5. Prepare the server: `server/install.sh <server address> <domain> ghcr.io/<owner>/<repository> release-key.pub`
6. In the GitHub repository, add the secret `DEPLOY_KEY` (the private key), and the variables `SITE_ADDRESS`, `DEPLOY_HOST_KEY` (the key type and key from `ssh-keyscan -t ed25519 <server address>`, after comparing the fingerprint with the one AWS shows), and `DEPLOY_HOST`. Add `DEPLOY_HOST` last, because it switches releases on.

Keep `infra/terraform.tfstate` safe. Terraform uses it to know which server is yours.

## Look after it

Run these on the server, in `/opt/paymatch`:

| Task | Command |
|---|---|
| See what is running | `sudo docker ps` |
| Read the app's log | `sudo docker logs --tail 100 paymatch-live-app-1` |
| Release an earlier version | `sudo ./deploy.sh <commit ID>`, if it is the current or previous one |
| Back up now | `sudo ./backup.sh` |
| Restore a backup | `sudo ./restore.sh backups/<file>.dump` |

A backup runs every night, and the newest 14 are kept. AWS also keeps daily copies of the whole disk for a week, in case the server itself is lost.

After a big change, follow the whole demo on the live site from `frontend`. It uses one of the 5 demos an hour that your address gets:

    SITE=https://<domain> npx playwright test -g "every payment"

## When something is wrong

- **A release failed:** the previous version is already running again. Read `last-failure.log`.
- **The site does not answer:** check `sudo docker ps`, then the app's log, then `sudo docker logs paymatch-live-caddy-1`.
- **The data is wrong:** restore the newest good backup. The current database is renamed, not deleted.

## Remove it

`terraform destroy` refuses to run, because it would delete the database. Take a last backup, copy it off the server, and remove `prevent_destroy` in `infra/main.tf` first.
