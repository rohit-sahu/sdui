# Troubleshooting

Always read the **first** error. Later errors are usually a result of it.

## Setup and build

| Symptom | Likely cause | Fix |
|---|---|---|
| `pnpm: command not found` | pnpm not installed | `corepack enable` or `npm i -g pnpm` |
| `pnpm install` fails on peer or version errors | Old Node | Use Node 18 or newer (20 recommended) |
| `pnpm typecheck` fails right after generation | The generated code was never compiled | Fix the first error, rerun. Share it with the team if it points to a contract mismatch. |
| "Cannot find module '@sdui/react'" | Workspace not linked | Run `pnpm install` at the repository root, not inside a package |
| Vite fails on `import.meta.env` types | Missing `vite-env.d.ts` | Check `src/vite-env.d.ts` exists in the package and the app |
| `mvn: command not found` or wrong Java | Tools missing | Install JDK 17+ and Maven 3.9+ (LOCAL_SETUP) |
| `invalid target release: 17` | Maven uses an older JDK | Set `JAVA_HOME` to JDK 17 and check `mvn -version` |
| Maven cannot download dependencies | Proxy or network | Configure `~/.m2/settings.xml` proxy or repository mirror |

## Backend startup

| Symptom | Likely cause | Fix |
|---|---|---|
| "step-token-secret must be at least 32 characters" | Short `SDUI_STEP_TOKEN_SECRET` | Use 32+ characters |
| Flowable cannot find a DMN engine, or the decision is not found | DMN starter or configurator missing, or the DMN did not deploy | Confirm the three Flowable dependencies in `pom.xml`. As an alternative replace them with `flowable-spring-boot-starter`. Check the DMN is under `src/main/resources/dmn/` and ends in `.dmn`. |
| Flyway error about a non-empty schema | Database already had Flowable tables | `FlywayConfig` sets `baselineOnMigrate`. If you changed it, restore it. For a messy database start from a new one. |
| `Table "SDUI_JOURNEY" not found` | Migration did not run | Check `db/migration/V1__journey.sql` exists and Flyway is on the classpath |
| `Unable to find a ... bean named creditCheckDelegate` | Bean name differs from the BPMN expression | The `@Component("creditCheckDelegate")` name must equal `${creditCheckDelegate}` |
| Port 8080 already in use | Another process | Stop it, or set `SERVER_PORT` (and the Vite proxy target) |
| PostgreSQL connection refused | Container not running | `docker compose up -d`, check `docker compose ps`, use the `postgres` profile |

## Running

| Symptom | Likely cause | Fix |
|---|---|---|
| Frontend shows mock screens | `VITE_USE_MOCK` is not `false`, or Vite was not restarted | Edit `.env.development`, restart `pnpm dev` |
| Vite log shows `ECONNREFUSED` | Backend down or another port | Start the backend, check the proxy target in `vite.config.ts` |
| Browser CORS error | Calling the backend directly from another origin | Use the proxy (empty `VITE_API_URL`) or set `SDUI_CORS_ALLOWED_ORIGINS` |
| Screen does not load: "We could not load your application" | API error | Network tab: look at the failing request and its `code` |
| Every submit returns 409 | Token expired, or the secret changed after a restart, or two backend instances have different secrets | Reload the page. Use the same `SDUI_STEP_TOKEN_SECRET` everywhere. |
| Submit returns 409 right after a 422 | Using the old token | The 422 response contains a **new** token. Always use the token of the latest response. |
| 422 on submit but the form looks valid | Server checks more than the client (type, option, async, cross-field) | Read `errors` in the response |
| A field you submit is not saved | It is not on the screen, or hidden by its rules | The server only stores visible, bound fields of the current screen |
| A computed field differs from what you sent | Server recalculation | By design. Fix the `computed` expression. |
| Rule works in the browser but fails on the server (or the reverse) | Operator or semantics differ between engines | Run the shared vectors on both (TESTING section 6) |
| Date rule off by one day | Time zones | Dates are ISO text. The server uses its own clock and zone. Align them. |
| Dropdown empty | Dependent param empty, unknown `ref`, or filter mismatch | Check `dataSource.params`, `datasources/<ref>.json` and the Network tab |
| State is not cleared when the country changes | Missing `dependsOn` | Add `dependsOn: ["applicant.address.country"]` |
| Upload says "file type not allowed" | Content is not PDF, PNG or JPEG | The server reads the file's bytes. A renamed file is rejected. |
| Required file field fails after upload (multiple instances) | The instance handling the submit cannot see the file | Use shared upload storage (DEPLOYMENT section 7) |
| Back button missing | `meta.allowBack: false`, or no history yet | Expected on the first screen |
| Back returns 400 | Same reasons | Expected |
| Screen change not visible | Config cache | Set `SDUI_CONFIG_CACHE_ENABLED=false` and rebuild resources, or restart |
| BPMN change not applied to my journey | Running journeys keep their process version | Start a new journey |
| A journey is stuck on "Please wait" | Async job failed or is waiting | Check `act_ru_job` and `act_ru_deadletter_job`, and the backend log |
| A rejection ends with "Application submitted" | The host app does not distinguish outcomes | Known limitation (PROJECT_PLAN) |
| Data lost after restart | In-memory H2 | Use PostgreSQL (mode D) |

## Tests

| Symptom | Likely cause | Fix |
|---|---|---|
| `ConfigLintTest`: "duplicate component id" | Two components share an `id` in one screen | Rename one |
| `ConfigLintTest`: "no shared screen for formKey" | BPMN uses a screen that exists only in a product folder (or a typo) | Add a shared screen, fix the typo, or extend the lint to check product folders |
| `ConfigLintTest`: "screenId must match file name" | Renamed file or copy-paste | Make them equal |
| `RulesTest` vector fails | Rule or operator differs from expectations. The json-logic-java library may not support an operator you use. | Check the vector. Test the operator alone. Consider a custom operator. |
| `JourneyFlowTest` fails on routing | DMN typing or deployment | Run it alone. Check the DMN, the process variables (`creditScore`, `selfEmployed`) and the gateway conditions. |
| `JourneyFlowTest` leaves files behind | Uploads folder | They go to `target/test-uploads`. `mvn clean` removes them. |
| Frontend tests fail on `jsdom` | Missing dev dependency | `pnpm install`, check `vitest.config.ts` |

## Collecting information for a bug report

1. The exact steps, product code and journey id (never paste real personal data).
2. The failing request and response from the Network tab (remove personal values).
3. Backend log lines around the time (the journey id is the process business key).
4. `select created_at, event_type, task_key, detail from sdui_journey_event where journey_id = '<id>' order by id;`
5. Versions: `java -version`, `node -v`, `pnpm -v`, and the commit ids of both repositories.
