# Deployment

> **Update:** Dockerfiles, `nginx.conf` and `docker-compose.full.yml` now exist in the repository (O1). They are unverified until the `docker` workflow is green and the stack has been run once. The templates below are older copies: prefer the files in the repository.

> **Status:** the generated projects contain **no** Dockerfile, Kubernetes manifests or CI pipeline.
> The files below are **templates** to review, adapt and test. They have not been run.
> Do not deploy to a real environment before the P0 items in [PROJECT_PLAN](PROJECT_PLAN.md), especially authentication.

## 1. What gets deployed

| Artefact | Built by | Runs as |
|---|---|---|
| `sdui-backend-0.1.0.jar` | `mvn -DskipTests package` | Java 21 process on port 8080 |
| `apps/journey-web/dist` | `pnpm build` | Static files behind nginx |
| PostgreSQL database | managed service or container | `sdui_*` tables (Flyway) and `act_*` tables (Flowable) |
| Upload storage | volume or object storage | Files per journey |

Screens, products, BPMN and DMN are packaged **inside the backend jar**. A configuration change means a new backend artefact.

```mermaid
flowchart LR
  user["Browser"] --> lb["Load balancer with TLS"]
  lb --> web["nginx: static frontend and /api proxy"]
  web -->|"/api/"| be1["Backend instance 1"]
  web -->|"/api/"| be2["Backend instance 2"]
  be1 --> pg[("PostgreSQL")]
  be2 --> pg
  be1 --> fs[("Shared upload storage")]
  be2 --> fs
```

## 2. Build

```bash
# backend
cd sdui-backend && mvn -B clean verify && mvn -B -DskipTests package

# frontend (commit pnpm-lock.yaml first, then use --frozen-lockfile)
cd sdui-platform && pnpm install --frozen-lockfile && VITE_USE_MOCK=false pnpm build
```

`VITE_USE_MOCK=false` is **mandatory**, otherwise the build contains the mock client.
Keep `VITE_API_URL` empty and serve `/api` from the same origin as the static files. That avoids CORS.

## 3. Backend configuration

| Variable | Production value |
|---|---|
| `SPRING_PROFILES_ACTIVE` | `prod` (loads `application-deployed.yml` and enables SecretGuard. The `postgres` profile does neither.) |
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | Your database. Take the password from a secret store. |
| `SDUI_STEP_TOKEN_SECRET` | Random 32+ characters, identical on all instances (`openssl rand -base64 48`) |
| `SDUI_UPLOADS_DIR` | A path on shared storage |
| `SDUI_CONFIG_CACHE_ENABLED` | `true` |
| `JAVA_TOOL_OPTIONS` | `-XX:MaxRAMPercentage=75` |

Rotating the step-token secret invalidates all tokens. Clients recover on their own: a 409 makes them reload the current step.

## 4. Container templates (not generated)

`sdui-backend/Dockerfile`:

```dockerfile
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B -DskipTests package

FROM eclipse-temurin:21-jre
RUN useradd --system --uid 1001 sdui
WORKDIR /app
COPY --from=build /src/target/sdui-backend-0.1.0.jar app.jar
RUN mkdir -p /data/uploads && chown -R sdui /data
USER sdui
ENV SDUI_UPLOADS_DIR=/data/uploads JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
```

`sdui-platform/Dockerfile`:

```dockerfile
FROM node:20-alpine AS build
WORKDIR /app
RUN corepack enable
COPY pnpm-workspace.yaml package.json ./
COPY pnpm-lock.yaml* ./
COPY packages ./packages
COPY apps ./apps
RUN pnpm install
ENV VITE_USE_MOCK=false
RUN pnpm --filter journey-web build

FROM nginx:1.27-alpine
COPY --from=build /app/apps/journey-web/dist /usr/share/nginx/html
COPY nginx.conf /etc/nginx/conf.d/default.conf
EXPOSE 80
```

`sdui-platform/nginx.conf`:

```nginx
server {
  listen 80;
  root /usr/share/nginx/html;
  index index.html;
  client_max_body_size 6m;

  location /api/ {
    proxy_pass http://backend:8080;
    proxy_set_header Host $host;
    proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
    proxy_set_header X-Forwarded-Proto $scheme;
  }
  location / { try_files $uri /index.html; }
}
```

Add security headers (Content-Security-Policy, X-Content-Type-Options, Referrer-Policy) at nginx or the ingress.

## 5. Docker Compose (template)

Save as `docker-compose.full.yml` in the parent `sdui/` folder:

```yaml
services:
  postgres:
    image: postgres:16
    environment:
      POSTGRES_DB: sdui
      POSTGRES_USER: sdui
      POSTGRES_PASSWORD: ${DB_PASSWORD:?set DB_PASSWORD}
    volumes: [ "pg:/var/lib/postgresql/data" ]
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U sdui -d sdui"]
      interval: 5s
      retries: 10
  backend:
    build: ./sdui-backend
    depends_on:
      postgres: { condition: service_healthy }
    environment:
      SPRING_PROFILES_ACTIVE: prod
      SDUI_CORS_ALLOWED_ORIGINS: http://localhost:8081      DB_URL: jdbc:postgresql://postgres:5432/sdui
      DB_USER: sdui
      DB_PASSWORD: ${DB_PASSWORD:?set DB_PASSWORD}
      SDUI_STEP_TOKEN_SECRET: ${SDUI_STEP_TOKEN_SECRET:?set SDUI_STEP_TOKEN_SECRET}
    volumes: [ "uploads:/data/uploads" ]
  web:
    build: ./sdui-platform
    depends_on: [ backend ]
    ports: [ "8081:80" ]
volumes:
  pg:
  uploads:
```

```bash
export DB_PASSWORD='choose-a-password'
export SDUI_STEP_TOKEN_SECRET="$(openssl rand -base64 48)"
docker compose -f docker-compose.full.yml up --build      # open http://localhost:8081
```

## 6. Kubernetes (outline)

Create a Deployment with 2 or more replicas of the backend image, a Service on port 8080, and an Ingress with TLS
that routes `/` to the web container and `/api` to the backend. Pass `DB_*` and `SDUI_STEP_TOKEN_SECRET` from a Secret.
Use `/actuator/health` for readiness (initial delay about 30 s) and liveness (about 60 s) probes. Mount a
**ReadWriteMany** volume at `/data/uploads` whenever there is more than one replica. Start with requests of
250m CPU and 512Mi memory and a 1Gi memory limit, then tune from measurements.

## 7. Rules for more than one backend instance

| Rule | Why |
|---|---|
| Use PostgreSQL, never in-memory H2 | Each instance would otherwise have its own database |
| Same `SDUI_STEP_TOKEN_SECRET` everywhere | A token issued by one instance must verify on another |
| **Shared upload storage** | A file uploaded on instance A must be visible on instance B at submit. Otherwise the file id is unknown, the file is dropped, and a required file field fails. |
| Upgrade one instance first | Flyway and Flowable may change the schema at startup |
| Same artefact version on all instances | Screens and processes are inside the jar |

## 8. Database

| Topic | Guidance |
|---|---|
| Our tables | Created by Flyway (`V1__journey.sql`). Add changes as new migration files. Never edit an applied one. |
| Flowable tables | Created and upgraded by Flowable (`flowable.database-schema-update=true`). For strict change control set it to `false` and apply Flowable's SQL scripts yourself. |
| Backups | Back up the whole database. Journey data and Flowable state must be restored **together**. |
| History growth | `flowable.history-level=audit`. Plan a job to remove old history and old completed journeys. |
| Personal data | `sdui_journey.data_json` is clear text. Add disk or column encryption and a retention policy. |

## 9. Releasing changes

| Change | Process | Effect on journeys in progress |
|---|---|---|
| Code only | Build, test, deploy | None |
| Screen JSON | Deploy a new backend | New journeys use the new screens. Running journeys keep the screens they started with (config pinning, ADR-0002; unverified until CI is green). Product routing is not pinned yet. Keep changes backward compatible: do not rename `bind` paths or remove required fields without a plan. |
| BPMN or DMN | Deploy a new backend | New definitions apply to **new** journeys. Running ones finish on their old version. |
| New product | Add a product folder, deploy | None |
| Database | New Flyway migration | Runs at startup |

Do not remove a user task from a BPMN while journeys may still wait on it. Add new tasks and retire old ones later.

**Rollback:** redeploy the previous artefact. Flyway migrations only move forward, so make each migration compatible
with the previous release (add columns, do not drop them). Restore from backup only for destructive mistakes.

## 10. CI template (GitHub Actions)

```yaml
name: ci
on: [push, pull_request]
jobs:
  backend:
    runs-on: ubuntu-latest
    defaults: { run: { working-directory: sdui-backend } }
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with: { distribution: temurin, java-version: '21', cache: maven }
      - run: mvn -B verify
  frontend:
    runs-on: ubuntu-latest
    defaults: { run: { working-directory: sdui-platform } }
    steps:
      - uses: actions/checkout@v4
      - uses: pnpm/action-setup@v4
        with: { version: 9 }
      - uses: actions/setup-node@v4
        with: { node-version: 20, cache: pnpm, cache-dependency-path: sdui-platform/pnpm-lock.yaml }
      - run: pnpm install --frozen-lockfile
      - run: pnpm typecheck
      - run: pnpm test
      - run: VITE_USE_MOCK=false pnpm build
```

This assumes both projects are folders of one repository. For separate repositories drop `working-directory` and the path prefix.

## 11. Production readiness checklist

**Must have before real users (P0):**

- [ ] Baseline verified (README checklist)
- [ ] Authentication (OIDC) and journey ownership checks (today `GET /current` hands a fresh step token to anyone with a journey id)
- [ ] Secrets (step-token secret, database password) from a secret store
- [ ] PostgreSQL with tested backups, TLS everywhere
- [ ] Rate limiting on `POST /journeys`, `/validate`, `/documents`
- [ ] Shared or object storage for uploads, plus a malware scan
- [ ] Demo `CreditCheckDelegate`, `SubmitApplicationDelegate`, `PanVerifier` replaced by real integrations
- [ ] Frontend built with `VITE_USE_MOCK=false`
- [ ] CI runs all tests on every change
- [ ] Logs contain no personal data or tokens

**Should have:** screen version pinning, metrics and tracing with alerts, retention jobs, security headers,
a load test (target p95 under 300 ms without slow integrations), an accessibility audit, and a runbook.

## 12. Operations

| Task | How |
|---|---|
| Health | `GET /actuator/health` (only `health` and `info` are exposed) |
| Follow one journey | Query `sdui_journey_event` by journey id (events hold no form data) |
| A journey looks stuck | Check `act_ru_task` (active task), `act_ru_job` and `act_ru_deadletter_job` (failed jobs) |
| Change token lifetime | `SDUI_SECURITY_STEP_TOKEN_TTL=30m` |
