# Local Setup (step by step)

Goal: run the frontend alone (mock mode), the backend alone, and the full stack.
Allow 30 to 60 minutes the first time, mostly for dependency downloads.

## 1. Prerequisites

| Tool | Version | Needed for | Check with |
|---|---|---|---|
| JDK | 17 or newer | Backend | `java -version` |
| Maven | 3.9 or newer | Backend | `mvn -version` |
| Node.js | 18 or newer (20 recommended) | Frontend | `node -v` |
| pnpm | 9 or newer | Frontend | `pnpm -v` |
| Git | any recent | Source control | `git --version` |
| curl, jq | any | API smoke tests (jq is optional) | `curl --version` |
| Docker | any recent (optional) | PostgreSQL through compose | `docker --version` |

### macOS (Homebrew)

```bash
brew install openjdk@17 maven node git jq
corepack enable            # provides pnpm
```

If `java -version` does not show 17, follow the Homebrew hint to link the JDK or set `JAVA_HOME`.

### Ubuntu or Debian

```bash
sudo apt update && sudo apt install -y openjdk-17-jdk maven git curl jq
# Node: install with nvm (https://github.com/nvm-sh/nvm), then
nvm install 20 && corepack enable
```

### Windows

Use WSL2 with Ubuntu and follow the Ubuntu steps. Keep the projects inside the WSL file system
(for example `~/sdui`), not under `/mnt/c`. Installs and file watching are much faster there.

## 2. Get the code

Put the generator scripts in an empty folder and run them:

```bash
mkdir sdui && cd sdui
chmod +x create-sdui-*.sh
./create-sdui-platform.sh      # ./sdui-platform  (frontend, runs pnpm install)
./create-sdui-backend.sh       # ./sdui-backend   (backend, runs mvn compile)
./create-sdui-docs.sh sdui-docs && ./create-sdui-docs-part2.sh sdui-docs && ./create-sdui-docs-part3.sh sdui-docs
```

Each script refuses to overwrite an existing project folder. To start over, delete the folder and rerun.
Each project is already a Git repository when Git is installed. Make the first commit:

```bash
(cd sdui-platform && git add -A && git commit -m "Baseline")
(cd sdui-backend  && git add -A && git commit -m "Baseline")
```

## 3. Verify the frontend

```bash
cd sdui-platform
pnpm install
pnpm typecheck
pnpm test
```

Expected: no type errors and passing tests. This code has never been compiled before. If typecheck reports
errors, fix the **first** one and rerun, because later errors are often caused by it.

## 4. Run the frontend alone (mock mode)

```bash
pnpm dev
```

Open http://localhost:5173. Mock mode is the default (`apps/journey-web/.env.development` has `VITE_USE_MOCK=true`).

1. A "Tell us about yourself" screen appears with progress steps.
2. Fill it in (values in section 7). Country India loads the State list. Salaried shows Company name.
3. Click Continue and confirm. A "Review your application" screen appears with a Back button.
4. Click "Submit application". A green "Application submitted" message appears.

Mock mode needs no backend and saves nothing.

## 5. Verify and run the backend

In a second terminal:

```bash
cd sdui-backend
mvn test
```

The first run downloads dependencies and can take several minutes. Expected: `BUILD SUCCESS`.

| Test class | What it proves |
|---|---|
| `RulesTest` | Custom JsonLogic operators and the shared rule vectors |
| `ValidationTest` | Server validation, field whitelist, computed fields |
| `StepTokenServiceTest` | Token signing, tamper and replay rejection |
| `ConfigLintTest` | Every screen JSON is well formed and every BPMN `formKey` has a shared screen |
| `JourneyFlowTest` | Real Flowable process, DMN routing, 422, 409, back navigation, second product |

Start it and check it:

```bash
mvn spring-boot:run                              # wait for "Started SduiBackendApplication"
curl -s localhost:8080/actuator/health           # {"status":"UP"}
curl -s localhost:8080/api/v1/products
curl -s -X POST localhost:8080/api/v1/journeys -H 'Content-Type: application/json' \
     -d '{"productCode":"PERSONAL_LOAN"}'        # JSON with "status":"SCREEN"
```

The default database is in-memory H2, so journeys are lost when the backend stops.

## 6. Run the full stack

1. Keep the backend running.
2. Stop the frontend (Ctrl+C).
3. Edit `sdui-platform/apps/journey-web/.env.development`:
   ```
   VITE_USE_MOCK=false
   VITE_API_URL=
   ```
   Leave `VITE_API_URL` empty. Vite proxies `/api` to `http://localhost:8080`.
4. Start the frontend again (`pnpm dev`). Vite reads env files only at startup.
5. Open http://localhost:5173 with the browser Network tab open. You should see `POST /api/v1/journeys` return 201.

PostgreSQL instead of H2:

```bash
cd sdui-backend
docker compose up -d
SPRING_PROFILES_ACTIVE=postgres mvn spring-boot:run
```

## 7. Try the main scenarios

Values for the personal details screen:

| Field | Value |
|---|---|
| Full name | Asha Rao |
| Date of birth | 1990-05-10 |
| Mobile | 9876543210 |
| PAN | ABCDE1234F (5 letters, 4 digits, 1 letter) |
| Country / State | India / Karnataka |
| Employment type | Salaried, company Acme |
| Monthly income | 40000 |
| Loan amount / Tenure | keep the defaults |
| Nominee 1 | Ravi, share 100 |
| ID proof | a real PDF, PNG or JPEG under 5 MB |
| Terms | tick the box |

| Scenario | What to do | Expected result (full stack) |
|---|---|---|
| Happy path | Submit the values, then submit the review, then Finish | Review shows credit score 600 and an EMI near 6,700. Confirmation shows a reference like `APP-1A2B3C4D`. |
| Rejection (DMN) | Monthly income 15000 | "We cannot proceed" screen (score below 500) |
| Self-employed route | Self-employed, income 40000 | "Tell us about your business" screen before review |
| Validation errors | Click Continue on an empty form | Error summary, field errors, focus on the first invalid field. No request is sent. |
| Server-side validation | Send bad data with curl (TESTING.md) | HTTP 422 with field errors |
| Back | Click Back on the review screen | Personal details return with your data |
| Dependent dropdown | Change Country to USA | State is cleared and offers California and New York |
| Wrong file | Rename a text file to `.pdf` and upload | Rejected: the server checks content, not the name |
| Second product | Open `/?product=AUTO_LOAN` | Auto-loan review screen. Same frontend. |
| Resume | Open `/?journeyId=<id from the Network tab>` | The current screen of that journey |
| Stale step | Open the same journey in two tabs, submit in one, then the other | The second tab reloads to the current step (409 handled) |

## 8. Reset to a clean state

| What | How |
|---|---|
| Backend data (H2) | Restart the backend |
| Backend data (PostgreSQL) | `docker compose down -v`, then `docker compose up -d` |
| Uploaded files | Delete `sdui-backend/data/uploads` |
| Frontend dependencies | Delete `node_modules` folders, run `pnpm install` |

## 9. Done checklist

- [ ] `pnpm typecheck` and `pnpm test` pass
- [ ] Mock mode: you completed the two-screen journey
- [ ] `mvn test` passes and `/actuator/health` returns `UP`
- [ ] Full stack: happy path, rejection path and Back all work

Problems? See [TROUBLESHOOTING](TROUBLESHOOTING.md).
