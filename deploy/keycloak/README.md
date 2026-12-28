# Keycloak runbook

Status: unverified. The compose file and realm were written without being run.

## What the repository gives you
- `docker-compose.auth.yml`: Keycloak 26 in production mode (`start`), its own PostgreSQL, realm import, no published management port.
- `realm-sdui.json`: realm `sdui` with a public client `sdui-web` (authorization code with PKCE, no implicit flow, no password grant),
  an audience mapper that puts `sdui-api` in access tokens, brute-force protection, a 12-character password policy,
  short access tokens (5 minutes), refresh token rotation and login events. There are no users in the file on purpose.

## First start
1. `cp .env.example .env` and set `KEYCLOAK_DB_PASSWORD` and `KEYCLOAK_ADMIN_PASSWORD`.
2. `docker compose -f docker-compose.full.yml -f deploy/docker-compose.auth.yml up --build`.
3. Open http://localhost:8180, sign in as the bootstrap admin, switch to realm `sdui`, create a user with a password
   (Users, Add user, then Credentials, uncheck "Temporary" only for a local trial).
4. Open http://localhost:8081 and sign in as that user.

## Before this is production
These are NOT done by the files in this repository:
- **TLS.** Put a reverse proxy or ingress with a real certificate in front. Set `KEYCLOAK_PUBLIC_URL=https://auth.your-domain`,
  and replace the localhost redirect URIs and web origins in the realm (Clients, sdui-web) with your real https URLs.
- **Permanent admin.** Create a named admin in the master realm with MFA, then delete the bootstrap admin. Do not expose `/admin` to the internet:
  restrict it at the proxy to your office or VPN addresses.
- **High availability.** This is one node. Production needs two or more Keycloak nodes behind the proxy sharing the database, a database
  with replication, and a tested failover.
- **Backups.** Back up the `keycloak` database on a schedule and test a restore. The realm file is only the starting point, not a backup.
- **Mail and recovery.** Configure SMTP (Realm settings, Email) so password reset works. Decide on MFA (Authentication, Required actions, Configure OTP).
- **Upgrades.** Pin the image tag, read the release notes, back up first, and upgrade one minor version at a time.
- **Monitoring.** Scrape the management port (9000) from inside your network only: `/health/ready` and `/metrics`.
- **Secrets.** Move `KEYCLOAK_DB_PASSWORD` and the admin password into Vault (Phase 10) instead of `.env`.
- **Audit.** Events are on (30 days). Ship them to your log system if you need longer retention.
