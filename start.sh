#!/usr/bin/env bash
# start.sh - start, stop and inspect the whole SDUI stack (PostgreSQL, Vault, Keycloak, backend, web) for one environment.
# Unverified until it has been run once. See deploy/README.md. Works with bash 3.2 (macOS).
set -euo pipefail

ROOT=$(cd "$(dirname "$0")" && pwd)
cd "$ROOT"

say()  { printf '\n== %s\n' "$*"; }
warn() { printf 'WARNING: %s\n' "$*" >&2; }
die()  { printf 'ERROR: %s\n' "$*" >&2; exit 1; }

usage() {
  cat <<'USAGE'
Usage: ./start.sh <local|dev|stage|prod> [action] [services...]

Actions:
  up (default)      build and start everything (or only the named services and what they need)
  down              stop and remove the containers (volumes are kept)
  restart           down, then up
  status            show the containers
  logs [service]    follow the logs
  build [service]   build the images only
  config            check the compose files for this environment
  vault-unseal      unseal Vault by hand (asks for three unseal keys). Use after a restart when the init file is not on this host.
  rotate-step-key   add a new step-token signing key to Vault and make it active. Old keys keep working until you remove them.
  reset             DELETE all data (volumes, generated secrets) of this environment. Asks for confirmation.

Any KEY=VALUE in deploy/env/<environment>.env can be overridden from the shell, for example:  WEB_PORT=9000 ./start.sh local up
Services: postgres vault keycloak-db keycloak backend web
USAGE
  exit "${1:-1}"
}

[ $# -ge 1 ] || usage 1
ENV_NAME=$1; shift
case "$ENV_NAME" in
  -h|--help|help) usage 0 ;;
  local|dev|stage|prod) ;;
  *) usage 1 ;;
esac
ACTION=up
if [ $# -gt 0 ]; then ACTION=$1; shift; fi

command -v docker >/dev/null 2>&1 || die "docker is not installed"
docker compose version >/dev/null 2>&1 || die "docker compose v2 is required"
command -v openssl >/dev/null 2>&1 || die "openssl is required"
case "$ACTION" in
  config) ;;
  *) docker info >/dev/null 2>&1 || die "the docker daemon is not running" ;;
esac

RUNTIME="$ROOT/deploy/.runtime/$ENV_NAME"
mkdir -p "$RUNTIME"
chmod 700 "$RUNTIME"

# KEY=VALUE lines. A variable that is already set in the environment is not overridden.
load_env_file() {
  local file=$1 line key value
  [ -f "$file" ] || return 0
  while IFS= read -r line || [ -n "$line" ]; do
    case "$line" in ''|'#'*) continue ;; esac
    key=${line%%=*}
    value=${line#*=}
    case "$key" in ''|*[!A-Za-z0-9_]*) continue ;; esac
    if ! printenv "$key" >/dev/null 2>&1; then export "$key=$value"; fi
  done < "$file"
}

ensure_secrets() {
  local f="$RUNTIME/secrets.env"
  if [ ! -f "$f" ]; then
    ( umask 077
      {
        echo "DB_PASSWORD=$(openssl rand -hex 24)"
        echo "KEYCLOAK_DB_PASSWORD=$(openssl rand -hex 24)"
        echo "KEYCLOAK_ADMIN=admin"
        echo "KEYCLOAK_ADMIN_PASSWORD=$(openssl rand -hex 16)"
      } > "$f" )
    echo "Generated $f (database and Keycloak admin passwords). Keep it private and back it up."
  fi
  load_env_file "$f"
}

load_env_file "$ROOT/deploy/env/$ENV_NAME.env"
ensure_secrets
if [ -f "$RUNTIME/vault.env" ]; then load_env_file "$RUNTIME/vault.env"; fi
export KEYCLOAK_REALM_FILE="$RUNTIME/realm-sdui.json"

check_env() {
  case "${WEB_PUBLIC_URL:-}${KEYCLOAK_PUBLIC_URL:-}" in
    *REPLACE-ME*|'') die "set WEB_PUBLIC_URL and KEYCLOAK_PUBLIC_URL in deploy/env/$ENV_NAME.env (or export them)" ;;
  esac
  case "$ENV_NAME" in
    stage|prod)
      case "$WEB_PUBLIC_URL" in https://*) ;; *) die "WEB_PUBLIC_URL must be https in $ENV_NAME (terminate TLS at your proxy)" ;; esac
      case "$KEYCLOAK_PUBLIC_URL" in https://*) ;; *) die "KEYCLOAK_PUBLIC_URL must be https in $ENV_NAME" ;; esac ;;
  esac
}

make_realm() {
  local uris origins post
  uris="\"$WEB_PUBLIC_URL/*\""
  origins="\"$WEB_PUBLIC_URL\""
  post="$WEB_PUBLIC_URL/*"
  if [ -n "${EXTRA_WEB_ORIGINS:-}" ]; then
    uris="$uris, \"$EXTRA_WEB_ORIGINS/*\""
    origins="$origins, \"$EXTRA_WEB_ORIGINS\""
    post="$post##$EXTRA_WEB_ORIGINS/*"
  fi
  sed -e "s|__REDIRECT_URIS__|$uris|" -e "s|__WEB_ORIGINS__|$origins|" -e "s|__POST_LOGOUT_URIS__|$post|" \
    "$ROOT/deploy/keycloak/realm-sdui.template.json" > "$KEYCLOAK_REALM_FILE"
}

COMPOSE=(docker compose --project-directory "$ROOT" -p "sdui-$ENV_NAME"
  -f "$ROOT/deploy/compose/common.yml" -f "$ROOT/deploy/compose/keycloak.yml"
  -f "$ROOT/deploy/compose/backend.yml" -f "$ROOT/deploy/compose/web.yml")
if [ "${EXPOSE_INFRA:-false}" = true ]; then COMPOSE+=(-f "$ROOT/deploy/compose/expose.yml"); fi

# ------------------------------------------------------------------ Vault
vault_exec() {  # vault_exec <vault arguments...>. Uses VAULT_ROOT_TOKEN when it is set.
  "${COMPOSE[@]}" exec -T -e "VAULT_TOKEN=${VAULT_ROOT_TOKEN:-}" vault vault "$@"
}

root_token() {
  if [ -n "${VAULT_ROOT_TOKEN:-}" ]; then printf '%s' "$VAULT_ROOT_TOKEN"; return 0; fi
  [ -f "$RUNTIME/vault-init.json" ] || die "no root token: $RUNTIME/vault-init.json is missing. Export VAULT_ROOT_TOKEN (generate one with 'vault operator generate-root')."
  sed -n 's/.*"root_token": *"\([^"]*\)".*/\1/p' "$RUNTIME/vault-init.json"
}

unseal_from_file() {
  local file=$1 n=0 key
  for key in $(awk '/"unseal_keys_b64"/{inkeys=1;next} /\]/{inkeys=0} inkeys' "$file" | tr -d ' ",'); do
    vault_exec operator unseal "$key" >/dev/null
    n=$((n + 1))
    if [ "$n" -ge 3 ]; then break; fi
  done
}

vault_bootstrap() {
  local init_file="$RUNTIME/vault-init.json" status i=0 role_id secret_id key
  say "Vault: waiting for the API"
  while :; do
    status=$(vault_exec status -format=json 2>/dev/null || true)
    case "$status" in *'"initialized"'*) break ;; esac
    i=$((i + 1))
    if [ "$i" -gt 60 ]; then
      "${COMPOSE[@]}" ps vault >&2 || true
      "${COMPOSE[@]}" logs --tail=40 vault >&2 || true
      die "Vault did not answer within 120 s. The last log lines are above."
    fi
    sleep 2
  done
  case "$status" in
    *'"initialized": false'*)
      say "Vault: initialising (5 key shares, 3 needed to unseal)"
      ( umask 077; vault_exec operator init -key-shares=5 -key-threshold=3 -format=json > "$init_file" )
      warn "The unseal keys and the root token are in $init_file. Anyone who can read it controls Vault. Move it off this host (deploy/README.md)."
      status=$(vault_exec status -format=json 2>/dev/null || true) ;;
  esac
  case "$status" in
    *'"sealed": true'*)
      if [ -f "$init_file" ]; then
        say "Vault: unsealing"
        unseal_from_file "$init_file"
      else
        die "Vault is sealed and $init_file is not on this host. Run: ./start.sh $ENV_NAME vault-unseal"
      fi ;;
  esac
  if [ -f "$RUNTIME/vault.env" ]; then echo "Vault: already configured"; return 0; fi

  say "Vault: configuring (secret engines, policy, AppRole, step-token keys, audit log)"
  VAULT_ROOT_TOKEN=$(root_token)
  vault_exec secrets enable -path=secret kv-v2 >/dev/null 2>&1 || true
  vault_exec secrets enable transit >/dev/null 2>&1 || true
  vault_exec write -f transit/keys/sdui-data >/dev/null
  vault_exec audit enable file file_path=/vault/logs/audit.log >/dev/null 2>&1 || true
  printf '%s\n' \
    'path "secret/data/sdui/step-token-keys" { capabilities = ["read"] }' \
    'path "transit/datakey/plaintext/sdui-data" { capabilities = ["update"] }' \
    'path "transit/decrypt/sdui-data" { capabilities = ["update"] }' \
    | vault_exec policy write sdui-backend - >/dev/null
  vault_exec auth enable approle >/dev/null 2>&1 || true
  vault_exec write auth/approle/role/sdui-backend token_policies=sdui-backend token_ttl=1h token_max_ttl=4h >/dev/null
  role_id=$(vault_exec read -field=role_id auth/approle/role/sdui-backend/role-id)
  secret_id=$(vault_exec write -f -field=secret_id auth/approle/role/sdui-backend/secret-id)
  if ! vault_exec kv get secret/sdui/step-token-keys >/dev/null 2>&1; then
    key=$(openssl rand -base64 48 | tr -d '\n')
    printf '{"active":"k1","key_k1":"%s"}' "$key" | vault_exec kv put secret/sdui/step-token-keys - >/dev/null
  fi
  ( umask 077; printf 'VAULT_ROLE_ID=%s\nVAULT_SECRET_ID=%s\n' "$role_id" "$secret_id" > "$RUNTIME/vault.env" )
  load_env_file "$RUNTIME/vault.env"
  echo "Vault: configured. The backend logs in with AppRole (saved in $RUNTIME/vault.env)."
}

vault_unseal_interactive() {
  local i
  for i in 1 2 3; do
    "${COMPOSE[@]}" exec vault vault operator unseal
  done
}

rotate_step_key() {
  local kid key
  VAULT_ROOT_TOKEN=$(root_token)
  kid="k$(date +%Y%m%d%H%M%S)"
  key=$(openssl rand -base64 48 | tr -d '\n')
  printf '{"active":"%s","key_%s":"%s"}' "$kid" "$kid" "$key" | vault_exec kv patch secret/sdui/step-token-keys - >/dev/null
  echo "New active step-token key: $kid. The backend picks it up within about 5 minutes. Old keys still verify; remove them with 'vault kv patch' once old tokens (60 minutes) are gone."
}

# ------------------------------------------------------------------ actions
wait_ready() {
  local url="http://127.0.0.1:${WEB_PORT:-8081}/api/v1/products" i=0
  command -v curl >/dev/null 2>&1 || return 0
  say "Waiting for the application ($url)"
  while [ "$i" -lt 90 ]; do
    if curl -fsS -o /dev/null "$url" 2>/dev/null; then echo "ready"; return 0; fi
    i=$((i + 1))
    sleep 3
  done
  warn "no answer after 270 s. Status and the last backend log lines follow."
  "${COMPOSE[@]}" ps >&2 || true
  "${COMPOSE[@]}" logs --tail=40 backend >&2 || true
}

summary() {
  say "Environment: $ENV_NAME (Spring profile ${SPRING_PROFILE})"
  echo "  Application : $WEB_PUBLIC_URL"
  echo "  Keycloak    : $KEYCLOAK_PUBLIC_URL   (admin: ${KEYCLOAK_ADMIN:-admin}, password in $RUNTIME/secrets.env)"
  echo "  Next        : sign in to Keycloak as admin, switch to realm 'sdui', create a user, then sign in to the application."
  echo "  Secrets     : $RUNTIME (database and Keycloak passwords, Vault unseal keys and root token, AppRole). Not in git."
  if [ "${SDUI_ALLOW_MOCK_ADAPTERS:-false}" = true ]; then
    warn "mock adapters are allowed (credit bureau, OTP, local-disk documents). Do not put real personal data into this environment."
  fi
}

do_up() {
  check_env
  make_realm
  "${COMPOSE[@]}" up -d --build postgres vault
  vault_bootstrap
  if ! "${COMPOSE[@]}" up -d --build "$@"; then
    "${COMPOSE[@]}" ps >&2 || true
    "${COMPOSE[@]}" logs --tail=40 backend >&2 || true
    die "a service did not start or did not become healthy. The last backend log lines are above. More: ./start.sh $ENV_NAME logs <service>"
  fi
  wait_ready
  summary
}

do_reset() {
  local answer
  printf 'This DELETES all volumes and generated secrets of "%s". Type the environment name to confirm: ' "$ENV_NAME"
  read -r answer
  [ "$answer" = "$ENV_NAME" ] || die "not confirmed"
  "${COMPOSE[@]}" down -v
  rm -rf "$RUNTIME"
  echo "Removed volumes and $RUNTIME"
}

case "$ACTION" in
  up)              do_up "$@" ;;
  restart)         "${COMPOSE[@]}" down; do_up "$@" ;;
  down)            "${COMPOSE[@]}" down ;;
  status)          "${COMPOSE[@]}" ps ;;
  logs)            "${COMPOSE[@]}" logs -f --tail=100 "$@" ;;
  build)           check_env; make_realm; "${COMPOSE[@]}" build "$@" ;;
  config)          check_env; make_realm; "${COMPOSE[@]}" config -q; echo "compose files for $ENV_NAME are valid" ;;
  vault-unseal)    vault_unseal_interactive ;;
  rotate-step-key) rotate_step_key ;;
  reset)           do_reset ;;
  *)               usage 1 ;;
esac
