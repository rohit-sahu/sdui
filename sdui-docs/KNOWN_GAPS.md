# Known Gaps

This register lists what is missing, unverified or wrong in the generated SDUI platform. It is the honest
starting point for the backlog. Update it when a gap closes. Do not delete rows; set the status instead.

Last reviewed: 2026-12-28

## How to read this page

| Field | Meaning |
|---|---|
| ID | Stable identifier. Refer to it in tickets and pull requests (for example "fixes S1"). |
| Priority | **P0**: fix before any real user data. **P1**: needed for a quality product. **P2**: growth item. |
| Confidence | **Confirmed**: visible in the code or docs. **Suspected**: likely, but not yet run or verified. |
| Status | **Open**, **In progress**, **Closed (date, PR)** |

Nothing in the generated code has been compiled or run. Treat every "Suspected" row as unverified until the
baseline work (section B) is done.

## A. Corrections to earlier statements

| ID | Earlier statement | Correct statement | Status |
|---|---|---|---|
| A1 | "35 component types" (FEATURES, PROJECT_PLAN, ARCHITECTURE) | The registry has **34** types. | In progress |
| A2 | For BPMN or DMN changes, running journeys keep their old version | BPMN versions are pinned, which is Flowable's standard behaviour. BPMN and DMN deploy separately here, so a running journey may evaluate the **latest DMN**. Confirmed by DmnVersioningTest on 2026-12-29. Mitigation: released decision keys are frozen and a change gets a new key (ADR-0008). | In progress |
| A3 | The error summary links to every invalid field | Links only work for components whose element id matches `f-<path>`. Radio groups, checkbox groups, repeater-level errors and file fields do not match, so those links do nothing. | In progress |
| A4 | LOCAL_SETUP and TESTING give expected outputs such as `BUILD SUCCESS` | These were written without running anything. | Open |
| A5 | The second product (`AUTO_LOAN`) proves "configuration only" | It overrides one screen and reuses the same process. It shows the mechanism, but not a product with different fields or flow. | In progress |

## B. Verification (largest risk)

| ID | Gap | Priority | Confidence | Status |
|---|---|---|---|---|
| V1 | The frontend has never been compiled, typechecked or tested | P0 | Confirmed | Open |
| V2 | The backend has never been compiled or run. Flowable, DMN and JPA have not been confirmed to work together in one transaction. | P0 | Confirmed | Open |
| V3 | No generator script has been run, including `bash -n`. Mermaid diagrams are unrendered. Documented commands are untested. | P0 | Confirmed | Open |
| V4 | No `pnpm-lock.yaml` and no Maven wrapper. Caret ranges make builds non-reproducible. | P0 | Confirmed | In progress |
| V5 | DMN wiring: the dependency combination, whether the DMN XML parses, and whether `nextStep` reaches the gateway | P0 | Suspected | Open |
| V6 | json-logic-java may differ from json-logic-js on `reduce`, null arithmetic (for example `null * 20`) and type coercion | P0 | Suspected | Open |
| V7 | Flowable autoconfiguration may pull in Spring Security and secure every endpoint | P0 | Suspected | In progress |
| V8 | `JourneyFlowTest` path-traversal check (`..%2Fsecret` expecting 404) may depend on MockMvc decoding. `classpath*:` scanning may behave differently inside a fat jar. | P1 | Suspected | Open |
| V9 | TypeScript strict-mode errors are likely on the first typecheck | P0 | Suspected | Open |
| V10 | Frontend tests cover only validation and the rule engine. No component tests. | P1 | Confirmed | In progress |
| V11 | `pom.xml` mixed Java 17 (`java.version`) with 21 (`maven.compiler.*`, `release`). Docs and CI said 17. | P0 | Confirmed | In progress |
| V12 | `spring-boot.version` was overridden to 3.4.1 while the parent is 3.5.16, and it also pinned the Boot plugin. Several version properties were unused. | P1 | Confirmed | In progress |
| V13 | `spring-boot-maven-plugin` was only in `pluginManagement`, so `mvn package` may not produce an executable jar. | P1 | Suspected | In progress |
| V14 | `sdui-platform/pnpm-workspace.yaml` contains the placeholder `allowBuilds: esbuild: set this to true or false`. It may break or be ignored by `pnpm install`, depending on the pnpm version. | P1 | Suspected | In progress |
| V15 | The client sent `credentials: 'include'` on every request, but after S10 the server sends no `Access-Control-Allow-Credentials`. A browser blocks such a cross-origin response. Same-origin deployments through nginx are not affected. | P1 | Suspected | In progress |

## C. Security

| ID | Gap | Priority | Status |
|---|---|---|---|
| S1 | No authentication or authorisation. A journey id (UUID) is the only access key. | P0 | In progress |
| S2 | `GET /current` gives a fresh step token to anyone with the id. `/draft`, `/validate` and `/documents` need no token and no auth. | P0 | In progress |
| S3 | No rate limiting on journey start, `/validate` or uploads. A future `CALL_API` handler could trigger SMS or email. | P0 | In progress |
| S4 | Uploads have no malware scan, use local disk, have no per-journey quota or cleanup, and no endpoint to retrieve a file | P0 | In progress |
| S5 | Personal data is stored in clear text in `data_json` and in upload files | P0 | In progress |
| S6 | `sensitive: true` only turns off browser autocomplete. The server returns sensitive values (for example the full PAN) in every response. | P0 | Open |
| S7 | `Idempotency-Key` is ignored. The client builds it as `taskId:actionId`, which repeats on a retry after a 422, so persisting keys later would clash. | P1 | Open |
| S8 | The default step-token secret is for development only. It has one key and no key id, so rotation is not smooth. | P0 | In progress |
| S9 | No security headers (CSP, nosniff, Referrer-Policy) | P1 | In progress |
| S10 | CORS sets `allowCredentials(true)` although no cookie auth exists. Revisit with CSRF once auth arrives. | P1 | In progress |
| S11 | No dependency, container or SBOM scanning | P1 | In progress |
| S12 | Consent is a boolean only, with no text version, timestamp or source. A problem in regulated products. | P1 | Open |
| S13 | The audit table has no actor, IP address or correlation id | P1 | In progress |
| S14 | No step-up authentication (OTP) before a sensitive final submit | P1 | In progress |
| S15 | The browser app keeps access tokens in sessionStorage, readable by any script on the page. A backend-for-frontend with an httpOnly cookie would avoid that. | P1 | Open |
| S16 | Data keys cannot be rotated, and rows written before encryption stay plain text until they are written again. Uploaded files are not encrypted. | P1 | Open |

## D. Backend and flow

| ID | Gap | Priority | Status |
|---|---|---|---|
| B1 | Screens are not versioned or pinned per journey. A deployment changes screens for journeys in progress. | P0 | In progress |
| B2 | `NAVIGATE` behaves like `SUBMIT` and ignores `target`. No jump or "edit from summary". Back is a simple stack of user tasks. | P1 | Open |
| B3 | `CALL_API` actions have no handlers (for example OTP resend) | P1 | Open |
| B4 | Back does not undo service tasks, so the credit check runs again going forward. Delegates are not designed to be idempotent. | P1 | In progress |
| B5 | `PROCESSING` has no timeout and no failed-job detection. A dead-lettered job leaves the user polling forever. The shipped flow has no async task, so this path was never exercised. | P1 | In progress |
| B6 | `FlowableObjectNotFoundException` maps to 409 `STALE_STEP`, so a wrong `processKey` looks like a stale step. Nothing checks `processKey`, `formKey` screens or routing at startup. A failing routing rule returns 500. | P0 | In progress |
| B7 | `ERROR` and `REDIRECT` statuses are never produced | P2 | In progress |
| B8 | `COMPLETED` has no outcome, so the host app cannot tell approved from rejected | P1 | In progress |
| B9 | No journey lifecycle: no expiry, abandon, cancel or reopen. No timers, reminders or session expiry. | P1 | Open |
| B10 | No support or admin API (timeline, find a journey, retry a failed job). SQL only. | P1 | Open |
| B11 | `CreditCheckDelegate`, `SubmitApplicationDelegate` and `PanVerifier` are placeholders. No connector framework, outbox or event publishing, and no hand-off to a core system. | P0 | In progress |
| B12 | JsonLogic rules are re-parsed on every evaluation. No benchmarks. | P2 | Open |
| B13 | No parallel paths, loops, call activities, boundary events or candidate groups for back-office work | P2 | Open |
| B14 | A submit is one transaction that includes service tasks, so a slow integration holds it. Delegates have no timeouts. | P1 | Open |
| B15 | No multi-tenancy. `channel` and `locale` are stored but unused. Products have no enabled flag, effective dates or eligibility. | P2 | Open |
| B16 | No canonical data model or JSON Schema. `bind` paths are free-form, one path can have different types on different screens, and PII is not classified. | P1 | In progress |
| B17 | `ConfigLintTest` checks `formKey` screens only in `shared/`, so a product-only screen fails wrongly. It does not check rule names, unique action ids, data-source refs, async-validator beans, `processKey` or DMN inputs. | P1 | In progress |

## E. Validation and rules

| ID | Gap | Priority | Status |
|---|---|---|---|
| R1 | Client and server rules can drift. The shared vector test exists for Java only. The frontend version is a snippet in TESTING.md, not generated. | P0 | In progress |
| R2 | **Unknown rule names are ignored on both sides.** A typo such as `minLenght` passes silently, and lint does not catch it. | P0 | In progress |
| R3 | An unevaluable rule is permissive on the client but invalid on the server, so a user can pass the client check and fail on the server | P1 | In progress |
| R4 | The server does not coerce types, so `"5"` stays a string. `email`, `phone` and `date` have no format check unless a rule is added. | P1 | In progress |
| R5 | The server checks submitted options only against **static** data sources. API and data-path options are not checked. | P1 | In progress |
| R6 | Only the first failing rule per field is reported. Messages have no parameters. No whole-application validation across screens. | P2 | Open |
| R7 | Async validators return only a boolean. No timeout, no caching, no custom message. | P1 | Open |
| R8 | Rule scope supports one repeater level. Nested repeaters are not handled. | P2 | Open |
| R9 | Dates are compared as ISO text. Client and server time zones can differ, and date and datetime formats are not validated. | P1 | In progress |
| R10 | JavaScript and Java truthiness differ for some values (empty array, `"0"`) | P2 | Open |
| R11 | `registerValidator` works on the client only | P2 | Open |

## F. Frontend

| ID | Gap | Priority | Status |
|---|---|---|---|
| F1 | An unknown component type renders nothing in production, but its `required` rule still applies. **A user can be stuck on an error for a field they cannot see.** The backend ignores `X-SDUI-Capabilities`. | P0 | In progress |
| F2 | The mock API has drifted from the backend: different texts, review fields and validations. It does not validate or route. | P1 | Open |
| F3 | `progress` is static per screen, so it is wrong on the self-employed path (2 of 2 on review, 2 of 3 on business details) | P1 | Open |
| F4 | i18n: messages are bundled in the host app and the locale is fixed. Most screen text is plain English, not keys. No backend bundles, RTL or plurals. | P1 | Open |
| F5 | Accessibility not audited. Errors in collapsed sections or inactive tabs stay hidden. No live region for async validation. Tooltip pattern needs review. | P1 | In progress |
| F6 | Missing components: searchable select, date range, address autocomplete, camera or liveness, e-signature, payment, captcha, map, table, key-value editor, PDF preview | P2 | Open |
| F7 | Contract attributes that are mostly unused: `style.icon`, `a11y.ariaDescription`, `a11y.role`, `events.onFocus`, `events.onClick`, `analyticsId` | P2 | Open |
| F8 | Performance: the whole form re-renders on each change, the runtime object is rebuilt each render, repeater keys are indexes, no code splitting | P2 | Open |
| F9 | The API client has no timeouts, cancellation or retry with backoff | P1 | In progress |
| F10 | Currency fields cannot hold decimals or negative numbers | P2 | In progress |
| F11 | The host app has no router, no real auth integration (it only reads a `sessionStorage` token) and no unsaved-changes warning | P1 | In progress |
| F12 | The SDK is not publishable: private, source entry point, no build, no type declarations, no versioned release | P1 | Open |
| F13 | Browser support is unspecified. `<dialog>`, `structuredClone` and `crypto.randomUUID` (mock) need modern browsers. | P2 | Open |
| F14 | One sample theme only. No dark mode, no print styles. Colour contrast not checked. | P2 | Open |
| F15 | No Storybook, visual regression, Playwright or axe | P1 | In progress |

## G. Operations and developer experience

| ID | Gap | Priority | Status |
|---|---|---|---|
| O1 | No Dockerfile, Compose, Kubernetes or CI in the repositories. The DEPLOYMENT.md versions are untested templates. | P0 | In progress |
| O2 | No lint or format tooling (ESLint, Prettier, Checkstyle or Spotless), no pre-commit hooks, no `.env.example`, no LICENSE, CHANGELOG, CODEOWNERS or ADR folder | P1 | In progress |
| O3 | No metrics, tracing, structured logs or correlation id. Health check is basic. | P1 | In progress |
| O4 | No retention or clean-up for journeys, uploads or Flowable history | P1 | Open |
| O5 | Multi-instance issues: uploads need shared storage, the config cache is per instance, and `flowable.database-schema-update=true` lets every node upgrade the schema at startup | P1 | In progress |
| O6 | No load or performance tests. The p95 target of 300 ms is unmeasured. | P1 | Open |
| O7 | No OpenAPI spec. `types.ts` and `Dto.java` are hand-written and can drift. No contract tests. | P1 | Open |
| O8 | No PowerShell generator. Windows users need WSL. | P2 | Open |
| O9 | Configuration ships inside the jar, so a screen or rule change needs a full backend deploy | P1 | Open |
| O10 | No Studio, JSON Schema, publish workflow, diff, rollback, simulation mode, rule builder or DMN decision audit | P2 | Open |
| O11 | `application-deployed.yml` sat in `src/main/` instead of `src/main/resources/`, so the stage and prod profiles loaded none of its settings. | P0 | In progress |
| O12 | DEPLOYMENT.md told operators to run with `SPRING_PROFILES_ACTIVE=postgres`. Only `prod`, `stage` or `deployed` load `application-deployed.yml` and enable SecretGuard, so a deployment as documented would use the development secret. | P0 | In progress |
| O13 | Keycloak runs as one node without TLS, backups, HA or monitoring in the repository. The compose file and realm are unverified. | P0 | In progress |
| O14 | Vault and Keycloak run as single nodes without TLS, auto-unseal, backups or monitoring. The Vault unseal keys and root token are stored on the same host as Vault. The compose files and start.sh are unverified. | P0 | Open |

## H. Documentation

| ID | Gap | Priority | Status |
|---|---|---|---|
| D1 | Written against unverified code (see V3 and A4) | P0 | Open |
| D2 | Inaccuracies listed in section A | P1 | Open |
| D3 | Missing: ADRs, operations runbook, data dictionary, threat-model document, OpenAPI, per-component examples for authors | P1 | Open |
| D4 | The first Part 2 was cut off by nested code fences and was replaced. If an older Part 2 was appended to `create-sdui-docs.sh`, delete everything after `echo "Part 1 of 3 written."` | P1 | Open |

## I. Planned but not built

| ID | Item | Priority | Status |
|---|---|---|---|
| I1 | Server-Sent Events (polling only today) | P1 | Open |
| I2 | Screen fragment library with includes and field-level overrides (today a product screen replaces the whole file) | P1 | Open |
| I3 | Config resolution order: tenant, product, channel, locale, variant (only product then shared exists) | P2 | Open |
| I4 | Generic REST connector framework | P1 | Open |
| I5 | Reusable BPMN call activities (KYC, payment, e-sign) | P2 | Open |
| I6 | Notifications, timers and abandoned-journey reminders | P2 | Open |
| I7 | Prefill from customer data or third parties | P2 | Open |
| I8 | Cross-device resume (magic link or OTP) | P2 | Open |
| I9 | Back-office or assisted mode with Flowable candidate groups | P2 | Open |
| I10 | Capability negotiation | P1 | In progress |
| I11 | Redis cache, Kafka events, funnel analytics | P2 | Open |
| I12 | A/B testing and feature flags | P2 | Open |
| I13 | Mobile renderer and offline mode | P2 | Open |
| I14 | AI-assisted screen generation | P2 | Open |

## Suggested closing order

1. **Baseline:** V1 to V9 and D1. Everything else depends on it.
2. **Block abuse before real data:** S1 to S6, S8, B6 and B11.
3. **Silent failures:** R2 (unknown rules pass), F1 (unseen required field), B6 (misleading 409), B17 (lint gaps).
4. **Safe releases:** B1 (screen pinning), A2 (DMN pinning check), O1 (CI and containers).
5. **Contract drift:** O7 (OpenAPI) and R1 (shared vectors on both engines).
6. **Quality pass:** A3 and F5 (accessibility), then F4 (i18n), F3 (progress) and F2 (mock drift).

## Maintenance

- Add a row when you find a gap. Use the next free ID in its section.
- When you close a gap, set the status to `Closed (date, PR link)`.
- Re-review this page at the start of each sprint and after each release.
