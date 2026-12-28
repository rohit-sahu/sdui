# Running the stack

Status: unverified. Nothing here has been run.

Commands (run from the repository root):

    ./start.sh local up              # everything in Docker on this machine
    ./start.sh local status
    ./start.sh local logs backend
    ./start.sh local down

Environments are local, dev, stage and prod (deploy/env/NAME.env). Stage and prod need https public URLs.

Compose files are in deploy/compose/:

- common.yml: network, PostgreSQL, Vault
- keycloak.yml: Keycloak and its own PostgreSQL
- backend.yml: Spring Boot backend
- web.yml: nginx with the built frontend
- expose.yml: publishes infrastructure ports on this machine (local only)

Images: sdui-backend/Dockerfile, sdui-platform/Dockerfile and deploy/keycloak/Dockerfile, each multi-stage.
PostgreSQL and Vault use the stock images.

## First start
start.sh generates passwords into deploy/.runtime/NAME/secrets.env, starts PostgreSQL and Vault, initialises and unseals
Vault (5 key shares, 3 needed), enables the engines, writes the policy, an AppRole and the first step-token key, then starts
Keycloak, the backend and the web app. Create a user in the Keycloak admin console (realm sdui), then sign in to the application.

## Actions
up (default), down, restart, status, logs, build, config, vault-unseal, rotate-step-key, reset. Run ./start.sh help for details.
Any value in deploy/env/NAME.env can be overridden from the shell, for example: WEB_PORT=9000 ./start.sh local up

## Prod and the mock adapters
prod.env sets SDUI_ALLOW_MOCK_ADAPTERS=false, so the backend refuses to start until real adapters replace the mock credit
bureau, the mock OTP and local-disk documents. For a rehearsal: SDUI_ALLOW_MOCK_ADAPTERS=true ./start.sh prod up
Do not put real personal data there.

## What is NOT production grade yet (O14)
- Vault: one node, no TLS on the private network, no auto-unseal. The unseal keys and root token are in
  deploy/.runtime/NAME/vault-init.json on the same host. Give the five keys to different people, delete the file, revoke
  the root token, and unseal with ./start.sh NAME vault-unseal. Add TLS, a second node and Raft snapshots before real data.
- Keycloak: one node, plain http behind your proxy, bootstrap admin, no SMTP, no backups, no MFA (see deploy/keycloak/README.md).
- PostgreSQL: one container with a volume. Use a managed or replicated database and test restores.
- Secrets in deploy/.runtime are plain files. Move them into your secret store.
- TLS and the edge: nothing here terminates TLS. Put a reverse proxy or ingress in front of WEB_PORT and KEYCLOAK_PORT.
- Flowable still updates its own schema at start (O5).

## Rotating the step-token key
./start.sh NAME rotate-step-key. The backend picks the new key up within about 5 minutes.
Old keys keep verifying until you remove them from the secret.
