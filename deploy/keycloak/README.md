# Keycloak

Status: unverified. The image and realm were written without being run.

The image is built by deploy/keycloak/Dockerfile (build step baked in, started with "start --optimized").
The realm comes from realm-sdui.template.json. start.sh fills in the redirect URIs for the environment and writes the result
to deploy/.runtime/NAME/realm-sdui.json, which Keycloak imports on first start. A realm import only runs when the realm does
not exist yet: later changes to the template do not apply to an existing realm, so change them in the admin console.

The realm has a public client sdui-web (authorization code with PKCE, no implicit flow, no password grant), an audience mapper
that puts sdui-api in access tokens, brute-force protection, a 12-character password policy, 5-minute access tokens, refresh
token rotation and login events. There are no users in the file on purpose.

## Before this is production (not done by the files in the repository)
- TLS: put a reverse proxy or ingress with a real certificate in front, and set KEYCLOAK_PUBLIC_URL to the https address.
- Permanent admin: create a named admin in the master realm with MFA, then delete the bootstrap admin. Do not expose /admin to the internet.
- High availability: this is one node. Production needs two or more nodes sharing a replicated database, and a tested failover.
- Backups: back up the keycloak database on a schedule and test a restore. The realm template is not a backup.
- Mail and recovery: configure SMTP so password reset works, and decide on MFA for users.
- Upgrades: pin the image version, read the release notes, back up first, upgrade one minor version at a time.
- Monitoring: scrape the management port (9000) from inside your network only (/health/ready and /metrics).
- Secrets: the generated passwords are in deploy/.runtime/NAME/secrets.env. Move them into Vault or your secret store.
- Audit: events are on for 30 days. Ship them to your log system if you need longer.
