# Running the Project (day to day)

First-time installation is in [LOCAL_SETUP](LOCAL_SETUP.md).

## 1. Run modes

| Mode | Frontend | Backend | Database | Use it for |
|---|---|---|---|---|
| A. Frontend only | `VITE_USE_MOCK=true` | not needed | none | UI and component work |
| B. Backend only | not needed | `mvn spring-boot:run` | H2 in memory | API, BPMN/DMN, validation, curl |
| C. Full stack, H2 | `VITE_USE_MOCK=false` | `mvn spring-boot:run` | H2 in memory | Feature work end to end |
| D. Full stack, PostgreSQL | `VITE_USE_MOCK=false` | profile `postgres` | PostgreSQL | Persistent data, SQL inspection |

```mermaid
flowchart LR
  subgraph A["Mode A: mock"]
    A1["Vite :5173"] --> A2["createMockApiClient in the browser"]
  end
  subgraph C["Modes C and D: full stack"]
    C1["Vite :5173"] -->|"proxy /api"| C2["Spring Boot :8080"]
    C2 --> C3[("H2 or PostgreSQL :5432")]
  end
```

## 2. Ports

| Port | Service |
|---|---|
| 5173 | Vite dev server |
| 8080 | Spring Boot backend |
| 5432 | PostgreSQL (docker compose) |

If you change the backend port (`SERVER_PORT`), change the proxy target in
`sdui-platform/apps/journey-web/vite.config.ts` too.

## 3. Commands

### Frontend (in `sdui-platform`)

| Command | Purpose |
|---|---|
| `pnpm install` | Install all workspace dependencies |
| `pnpm dev` | Start the host app on :5173 |
| `pnpm typecheck` | TypeScript check |
| `pnpm test` | Unit tests (Vitest) |
| `pnpm build` | Production build into `apps/journey-web/dist` |
| `pnpm --filter @sdui/react exec vitest` | Watch mode for SDK tests |

### Backend (in `sdui-backend`)

| Command | Purpose |
|---|---|
| `mvn test` | All tests (in-memory H2) |
| `mvn -Dtest=ValidationTest test` | One test class |
| `mvn -Dtest=JourneyFlowTest#backReturnsToThePreviousScreenAndKeepsData test` | One test method |
| `mvn spring-boot:run` | Start the API on :8080 |
| `mvn spring-boot:run -Dspring-boot.run.profiles=postgres` | Start with PostgreSQL |
| `mvn -DskipTests package` | Build `target/sdui-backend-0.1.0.jar` |
| `docker compose up -d` / `down` | Start or stop PostgreSQL |

## 4. Environment variables

### Frontend (Vite, fixed at build time)

| Variable | Default | Meaning |
|---|---|---|
| `VITE_USE_MOCK` | mock mode unless the value is exactly `false` | `false` makes the app call the backend |
| `VITE_API_URL` | empty (same origin) | API base URL. Leave empty when a proxy serves `/api`. |

> **Gotcha:** mock is the default, so a production build without `VITE_USE_MOCK=false` ships the mock client.

URL parameters of the host app: `?product=PERSONAL_LOAN` (default) or `AUTO_LOAN`, and `?journeyId=<id>` to resume.

### Backend

| Variable | Default | Meaning |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | none | `postgres` selects PostgreSQL defaults |
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | H2 in memory (postgres profile: local PostgreSQL) | Database connection |
| `SDUI_STEP_TOKEN_SECRET` | development-only value | Step token signing key. **32+ characters or the app will not start.** Same on every instance. |
| `SDUI_SECURITY_STEP_TOKEN_TTL` | `60m` | Step token lifetime |
| `SDUI_CONFIG_CACHE_ENABLED` | `true` | `false` re-reads screen, product and data-source JSON on every request |
| `SDUI_UPLOADS_DIR` | `./data/uploads` | Upload folder |
| `SERVER_PORT` | `8080` | HTTP port |
| `LOGGING_LEVEL_COM_SDUI` | `INFO` | `DEBUG` for our packages |

Every setting in `application.yml` can be overridden through environment variables (Spring relaxed binding).

## 5. Inspecting a running system

| Task | How |
|---|---|
| Health | `curl localhost:8080/actuator/health` |
| Verbose logs | `LOGGING_LEVEL_COM_SDUI=DEBUG mvn spring-boot:run` |
| What the browser exchanged | Developer tools, Network tab, filter `api/v1` |
| SQL access | Mode D: `docker compose exec postgres psql -U sdui -d sdui` |

```sql
select id, product_code, status, updated_at from sdui_journey order by updated_at desc limit 10;
select created_at, event_type, task_key, detail from sdui_journey_event where journey_id = '<id>' order by id;
select data_json from sdui_journey where id = '<id>';
select t.task_def_key_ from act_ru_task t join sdui_journey j on j.process_instance_id = t.proc_inst_id_ where j.id = '<id>';
```

There is no H2 web console. Use mode D when you need to look at data.

## 6. After changing something

| You changed | Do this |
|---|---|
| Screen, product or data-source JSON | Rebuild resources and set `SDUI_CONFIG_CACHE_ENABLED=false`, or restart |
| BPMN or DMN | Restart. Flowable deploys the change as a new version. Running journeys keep the old BPMN. Whether they keep the old DMN is unverified (see KNOWN_GAPS A2). |
| Java code | Restart |
| Flyway migration | Restart. Never edit an applied migration; add `V2__...sql`. |
| Frontend code | Vite hot-reloads |
| `.env.development` | Restart Vite |

## 7. Quick troubleshooting

| Symptom | Check first |
|---|---|
| Mock data when you expected the backend | `VITE_USE_MOCK=false` and Vite restarted |
| `ECONNREFUSED` in the Vite log | Backend not running on :8080 |
| Backend will not start (step-token message) | `SDUI_STEP_TOKEN_SECRET` shorter than 32 characters |
| Every submit returns 409 | Backend restarted with another secret, or the token expired. Reload the page. |
| Data vanished after a restart | You are on in-memory H2. Use mode D. |

More in [TROUBLESHOOTING](TROUBLESHOOTING.md).
