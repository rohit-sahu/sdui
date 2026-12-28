# Architecture

## 1. Principles

| Principle | Meaning in this code base |
|---|---|
| Server-driven UI | The UI is JSON. The frontend has no hardcoded screens. |
| Process-driven navigation | A Flowable BPMN process decides the next screen. The client never chooses it. |
| Rules as data | Visibility, required, enabled, computed values and cross-field validation are JsonLogic expressions evaluated by **both** the browser and the server. |
| Server is authoritative | The client validates for convenience. The server validates again and ignores anything it did not ask for. |
| Product = configuration | A product is a folder of JSON plus a process key. |
| Small process state | Flowable holds a few routing variables. The form data lives in our own table. |

## 2. System context

```mermaid
flowchart LR
  user["User (browser)"] --> web["journey-web: React app with @sdui/react"]
  web -->|"REST /api/v1"| api["sdui-backend: Spring Boot Journey API"]
  api --> flowable["Flowable engine: BPMN + DMN"]
  api --> catalog["Config catalog: products, screens, data sources"]
  api --> db[("SQL database: sdui tables + ACT tables")]
  flowable --> db
  api --> files[("Upload storage: local disk today")]
  api -.->|"future"| ext["Credit bureau, KYC, core system"]
```

## 3. Containers and responsibilities

| Container | Technology | Responsibility |
|---|---|---|
| Host app (`FE:apps/journey-web`) | React 18, Vite | Boots the SDK, chooses mock or real API, owns product code, locale and messages |
| Renderer SDK (`FE:packages/sdui-react`) | React, TypeScript, json-logic-js, DOMPurify | Turns screen JSON into UI, evaluates rules, validates, talks to the API |
| Journey API (`BE`) | Spring Boot 3.5, Java 21 | Turns the active Flowable task into a screen, validates and stores submissions, completes tasks |
| Flowable | Flowable 7.2 (embedded, BPMN + DMN) | Decides the next screen, runs service tasks and decision tables |
| Database | H2 in memory (default), PostgreSQL (profile `postgres`) | `sdui_journey`, `sdui_journey_event` (Flyway) and Flowable `ACT_*` tables |
| Upload storage | Local folder `./data/uploads` | Stores uploaded documents per journey (replace with object storage) |

## 4. Frontend architecture

### 4.1 Modules (`FE:packages/sdui-react/src`)

| Folder | Purpose |
|---|---|
| `schema/types.ts` | The contract: `ScreenDef`, `ComponentDef`, `ActionDef`, `ValidationRule`, `JourneyResponse` |
| `utils/` | Path helpers (`getIn`, `setIn`), masks, dates, formatting |
| `rules/ruleEngine.ts` | JsonLogic plus custom operators (`ageFrom`, `emi`, `regex`, `len`, `empty`, `round`, `today`, `date`) |
| `rules/state.ts` | `isVisible`, `isEnabled`, `isReadOnly`, `isRequired` |
| `validation/` | Field validators, tree walk over visible components, submit-data whitelist |
| `form/FormContext.tsx` | Form state (reducer): values, errors, touched, submitting |
| `runtime/RuntimeContext.tsx` | Action dispatch, upload, async validation, data sources, for components |
| `data/useDataSource.ts` | Static, API and data-path option lists with caching and dependent params |
| `registry/` | Component registry: `registerComponent(type, Component)` and defaults |
| `renderer/` | `DynamicComponent`, `ScreenRenderer`, `JourneyContainer` |
| `ui/shared/` | Field wrapper, button, tooltip, spinner, alert, dialog, stepper, error summary, action bar, grid, error boundary |
| `ui/inputs/`, `ui/display/`, `ui/layout/` | The concrete components |
| `api/client.ts`, `api/mockClient.ts` | Real HTTP client and an in-memory mock for backend-free work |
| `i18n/` | `I18nProvider` and `t()` with `{param}` interpolation |
| `theme/tokens.css` | Design tokens as CSS variables |

### 4.2 Provider tree and render pipeline

```mermaid
flowchart TD
  I18n["I18nProvider (locale, messages)"] --> JC["JourneyContainer (load, poll, redirect, complete)"]
  JC --> FP["FormProvider key=taskId"]
  FP --> JS["JourneyScreen (builds Runtime, runs actions, confirm dialog)"]
  JS --> RP["RuntimeProvider"]
  RP --> SR["ScreenRenderer (header, progress, error summary, grid, actions)"]
  SR --> DC["DynamicComponent per node"]
  DC -->|"resolve by type"| REG["Registry"]
  REG --> C["Concrete component (TextInput, SelectInput, Section, Repeater ...)"]
  C -->|"layout components"| DC
```

`FormProvider` has `key={taskId}`. A **new Flowable task** therefore creates a fresh form state. The
**same task** coming back (a 422 with errors) merges the server values and errors into the existing
state, so the user keeps what they typed.

### 4.3 What `DynamicComponent` does for each node

1. Computes visible, enabled, read-only and required from the node's JsonLogic rules.
2. Loads options (`useDataSource`) when the node has a `dataSource`.
3. Writes `computed` values into the form.
4. Clears the value when the node becomes hidden and has `clearWhenHidden`.
5. Clears the value when a path in `dependsOn` changes (for example country changes, so state is cleared).
6. Validates on blur (and on change after the first error), runs async validators on blur.
7. Renders the registered component inside a grid cell and an error boundary.

### 4.4 State and data flow

- Form values are a nested JSON object addressed by `bind` paths (`applicant.address.city`, `nominees.0.name`).
- Repeaters bind child paths relative to each item and expose `$item` and `$index` to rules.
- On submit the client sends only visible, bound values (`collectSubmitData`).

## 5. Backend architecture

### 5.1 Packages (`BE:src/main/java/com/sdui/platform`)

| Package | Purpose |
|---|---|
| `api` | Controllers, DTO records, `ApiException`, global exception handler |
| `journey` | `JourneyService` (core logic), entities, repositories, `JourneyStore`, `AuditService` |
| `flow` | Flowable `JavaDelegate` beans used by service tasks (`CreditCheckDelegate`, `SubmitApplicationDelegate`) |
| `catalog` | `ConfigCatalog` reads products, screens and data sources; `ProductDef` |
| `validation` | `ServerValidator`, `ScreenSanitizer`, `ScreenWalker`, `ComponentState`, `AsyncValidator`, `PanVerifier` |
| `rules` | `Rules`: JsonLogic plus the same custom operators as the frontend |
| `data` | `DataSourceService` for option lists |
| `upload` | `UploadService`: type sniffing, per-journey storage |
| `security` | `StepTokenService`: signed token bound to journey and task |
| `json` | `Jn`: path get/set/remove, deep merge, conversion helpers |
| `config` | Typed properties, CORS, Flyway customiser |

### 5.2 Resources (`BE:src/main/resources`)

| Path | Content |
|---|---|
| `processes/*.bpmn20.xml` | BPMN processes (auto-deployed by Flowable). Each user task has a `formKey`. |
| `dmn/*.dmn` | DMN decision tables (auto-deployed) |
| `products/<CODE>/product.json` | Product definition: `processKey`, `routingVariables` |
| `products/<CODE>/screens/*.json` | Screens that override shared screens for one product |
| `shared/screens/*.json` | Screens reused by every product |
| `datasources/*.json` | Option lists (optionally filtered by a parent value) |
| `db/migration/V*.sql` | Flyway migrations for our tables |

### 5.3 Submit pipeline

```mermaid
flowchart TD
  A["POST submit with X-Step-Token"] --> B["Load journey, verify token for journey and task"]
  B --> C["Task must still be the active task"]
  C --> D["Action must exist on this screen and be SUBMIT or NAVIGATE"]
  D --> E["ScreenSanitizer: whitelist visible bound fields, check types, replace file metadata, clearWhenHidden, recompute computed fields"]
  E --> F{"action.validate not false?"}
  F -->|"yes"| G["ServerValidator: field rules, JsonLogic rules, async validators"]
  G -->|"errors"| H["Return same screen with errors: HTTP 422"]
  G -->|"ok"| I["Save data, push step to history"]
  F -->|"no"| I
  I --> J["Evaluate product routing variables"]
  J --> K["taskService.complete: gateways, DMN, service tasks run"]
  K --> L["Render next active task, PROCESSING, or COMPLETED"]
```

Everything from step B to L runs in **one transaction**: journey data, Flowable state and the audit row
cannot drift apart. A failed submit rolls back completely.

## 6. How Flowable is used

| Concept | Use here |
|---|---|
| User task | One screen. `flowable:formKey` is the screen id (a JSON file name without extension). |
| Service task | Backend work with no screen (credit check, submit application). Implemented as Spring beans: `${creditCheckDelegate}`. |
| Business rule task + DMN | Routing decisions that business users can edit. `loan-routing.dmn` outputs `nextStep`. |
| Exclusive gateway | Chooses the next flow from `nextStep`. |
| Process variables | Only small values: `journeyId`, `productCode`, `creditScore`, `selfEmployed`, `nextStep`. |
| Process version | `startProcessInstanceByKey` binds the instance to the latest deployed version at start. The instance stays on it. |
| Change activity state | Used for **Back**: the engine moves the instance from the current task to the previous task. |
| Async executor | Enabled. If a task is not yet active the API answers `PROCESSING` and the client polls. |

### The demo process

```mermaid
flowchart TD
  start(("Start")) --> pd["User task: personalDetails"]
  pd --> cc["Service task: creditCheck"]
  cc --> dmn["Business rule task: routingDecision (DMN loanRouting)"]
  dmn --> gw{"routeGw: nextStep"}
  gw -->|"REJECT"| rej["User task: rejected"]
  gw -->|"BUSINESS"| biz["User task: businessDetails"]
  gw -->|"default REVIEW"| rev["User task: review"]
  rej --> endR(("End"))
  biz --> rev
  rev --> sub["Service task: submitApplication"]
  sub --> conf["User task: confirmation"]
  conf --> endA(("End"))
```

DMN `loanRouting` (hit policy FIRST):

| creditScore | selfEmployed | nextStep |
|---|---|---|
| below 500 | any | REJECT |
| 500 or more | below 1 (salaried) | REVIEW |
| 500 or more | 1 or more (self-employed) | BUSINESS |

The demo score is `min(900, 400 + monthlyIncome / 200)`, so a monthly income below 20,000 is rejected.
(The screen allows a minimum of 15,000, which makes the rejection path easy to demonstrate.)

## 7. Data model

```mermaid
erDiagram
  SDUI_JOURNEY ||--o{ SDUI_JOURNEY_EVENT : "audited by (logical, no foreign key)"
  SDUI_JOURNEY {
    string id PK
    string product_code
    string channel
    string locale
    string process_instance_id
    string status
    text data_json
    text history_json
    long version
    timestamp created_at
    timestamp updated_at
  }
  SDUI_JOURNEY_EVENT {
    long id PK
    string journey_id
    string event_type
    string task_key
    string detail
    timestamp created_at
  }
```

| Column | Meaning |
|---|---|
| `status` | `ACTIVE` or `COMPLETED` |
| `data_json` | The whole form data as one JSON object |
| `history_json` | Ordered list of completed user-task keys, used by Back |
| `version` | Optimistic locking (`@Version`); a concurrent update gives 409 |
| `process_instance_id` | Link to the Flowable process instance |

`sdui_journey_event.event_type` values: `START`, `SUBMIT`, `BACK`, `ACTION`, `VALIDATION_FAILED`, `COMPLETE`.
Events never contain form data, only the task key and a short detail.

Example `data_json`:

```json
{
  "applicant": { "fullName": "Asha Rao", "dob": "1990-05-10", "employmentType": "SALARIED", "monthlyIncome": 40000 },
  "loan": { "amount": 200000, "tenure": 36, "emi": 6700 },
  "scoring": { "creditScore": 600 },
  "nominees": [ { "name": "Ravi", "share": 100 } ],
  "application": { "ref": "APP-1A2B3C4D" }
}
```

## 8. Configuration resolution

For a journey of product `P` on a task with `formKey` `K`, the screen is read from:

1. `products/P/screens/K.json` (override), otherwise
2. `shared/screens/K.json`.

The screen is deep-copied for every response (the cached tree is never mutated), merged with the stored
journey data, and given a fresh `taskId` and `stepToken`. `meta.allowBack` is forced to false when there is
no history, and Back actions are removed in that case.

Config ids are checked against strict patterns (`^[A-Z][A-Z0-9_]{1,63}$` for product codes,
`^[a-z][a-z0-9-]{0,63}$` for screen and data-source ids), so user input cannot build a path outside the
config folders.

## 9. Validation architecture

| Level | Where | Examples | Implemented in |
|---|---|---|---|
| 1. Field | Client and server | required, min, max, length, pattern, email, phone, date range, file type and size | `validation/index.ts`, `ServerValidator` |
| 2. Cross-field | Client and server | "loan is at most 20 times income", nominee shares total 100 | JsonLogic `custom` rules |
| 3. Async or remote | Server (client triggers on blur) | PAN verification | `AsyncValidator` beans, `/validate` endpoint, re-run on submit |
| 4. Business | Server only | eligibility, credit score | DMN tables and Flowable service tasks |

Server-only extras: numeric fields must be numbers, choice fields must match a static option, uploaded files must
be ones this journey actually uploaded, and a `custom` rule that cannot be evaluated counts as **invalid**
(fail closed). On the client, an unevaluable rule falls back to a permissive default.

## 10. Rule-engine parity

The browser uses `json-logic-js`; the server uses `json-logic-java`. The custom operators are implemented
twice and must behave the same:

| Operator | Meaning |
|---|---|
| `ageFrom(date)` | Full years since a date |
| `today()`, `date(expr)` | Today's date, or resolve `today-18y`, `today+30d`, `today+3m` |
| `regex(value, pattern)` | Pattern found in the value |
| `len(x)` | Length of a string or array |
| `empty(x)` | True for null, empty string, false, empty array |
| `round(x, digits)` | Rounded number |
| `emi(principal, annualRatePercent, months)` | Monthly instalment |

Shared test cases live in `BE:src/test/resources/rule-vectors.json`. See [TESTING](TESTING.md) for how to
run the same file on the frontend.

## 11. Cross-cutting concerns

| Concern | Approach |
|---|---|
| Error handling | `ApiExceptionHandler` maps errors to JSON `{code, message}`. 409 means "step is stale, reload". 422 carries field errors in the normal response body. Spring MVC errors keep their own status. |
| Caching | Responses are `Cache-Control: no-store` (they contain tokens and personal data). `/datasources/*` is cacheable for 5 minutes. The config catalog caches parsed JSON in memory (`sdui.config.cache-enabled`). |
| Observability | Audit table, application logs, `/actuator/health`. Tracing and metrics are not set up yet. |
| i18n | Text fields accept a plain string or `{ key, default, params }`. The frontend resolves keys from its message file and falls back to `default`, then to the key. |
| Theming | CSS variables in `tokens.css`. `meta.theme: "brand-b"` adds the class `theme-brand-b` to the screen. |
| Accessibility | Labels and `aria-*` wiring, focus moves to the screen heading on a new screen, an error summary with links, `role="alert"` for errors. Not yet audited with automated tools. |

## 12. Key design decisions

| Decision | Reason | Trade-off |
|---|---|---|
| Journey data in our table, not Flowable variables | Keeps Flowable tables small, data easy to query and migrate | Delegates must use `JourneyStore` to read or write data |
| One transaction for submit | Data and process state stay consistent | Slow service tasks hold the transaction. Move them to async jobs if they are slow. |
| Server whitelists by screen definition | Prevents mass assignment | A field must exist on the screen to be stored |
| Step token bound to journey and task | Stops step skipping and replay | Tokens expire (default 60 minutes). An expired token gives 409 and the client reloads. |
| Back via change-activity-state and a history list | Works with the engine, keeps entered data | Service tasks already executed are not undone and run again on the way forward |
| Plain HTML and CSS variables, no UI library | No lock-in, easy per-tenant branding | We maintain our own components |
| Component registry with unknown-type fallback | Old clients degrade, products can add plugins | A new type must be registered in the client before backend screens use it |
| Mock API in the SDK | Frontend work does not wait for the backend | Mock and backend can drift. Keep sample screens aligned. |

## 13. Scalability and topology

- The API is stateless apart from the database. Run several instances behind a load balancer sharing one database.
- Do **not** use the default in-memory H2 with more than one instance. Use PostgreSQL.
- Uploads are stored on local disk. With several instances use a shared volume or move to object storage.
- Flowable's async executor works across nodes with a shared database. Plan history clean-up (`history-level: audit` is set).
- Screen JSON and the catalog cache are per instance. A new deployment replaces them.

## 14. Known limitations

1. No authentication or journey ownership. See [SECURITY](SECURITY.md).
2. Screens are not versioned per journey. A deployment changes screens for journeys in progress.
3. Polling instead of Server-Sent Events for async steps.
4. `X-SDUI-Capabilities` is sent but ignored. `Idempotency-Key` is sent but not stored.
5. The host app shows "Application submitted" for any completion, including the rejected path.
6. Shared-screen overrides replace the whole file. There are no field-level patches.
7. The whole form re-renders on each change. Move to selector-based state if screens grow past roughly 100 fields.
8. Repeater items use the index as key. Switch to ids before adding reordering.
9. The demo credit check, submit step and PAN verifier are placeholders.
