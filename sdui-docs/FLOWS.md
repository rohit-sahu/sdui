# Flows: sequence diagrams and step-by-step walkthroughs

The diagrams show what the **generated code** does. Class and file names are real.

1. [Journey state machine](#1-journey-state-machine)
2. [Start a journey](#2-start-a-journey)
3. [Submit a valid screen](#3-submit-a-valid-screen)
4. [Submit with validation errors (422)](#4-submit-with-validation-errors-422)
5. [Back navigation](#5-back-navigation)
6. [Field interaction in the browser](#6-field-interaction-in-the-browser)
7. [Async field validation (PAN)](#7-async-field-validation-pan)
8. [Dependent dropdown](#8-dependent-dropdown)
9. [File upload](#9-file-upload)
10. [Autosave and save draft](#10-autosave-and-save-draft)
11. [Stale, replayed or forged step (409)](#11-stale-replayed-or-forged-step-409)
12. [Resume a journey](#12-resume-a-journey)
13. [Processing (async) step](#13-processing-async-step)
14. [Completion and rejection](#14-completion-and-rejection)
15. [How a screen is built](#15-how-a-screen-is-built)
16. [Mock mode](#16-mock-mode)
17. [Onboarding a new product](#17-onboarding-a-new-product)

---

## 1. Journey state machine

```mermaid
stateDiagram-v2
  [*] --> ACTIVE : POST /journeys
  ACTIVE --> ACTIVE : submit moves to the next user task
  ACTIVE --> ACTIVE : back moves to the previous user task
  ACTIVE --> ACTIVE : draft saved or validation failed
  ACTIVE --> COMPLETED : the Flowable process ends
  COMPLETED --> [*]
```

`sdui_journey.status` is `ACTIVE` or `COMPLETED`. Submit, back and draft on a completed journey return 409.

---

## 2. Start a journey

```mermaid
sequenceDiagram
  autonumber
  actor U as User
  participant FE as JourneyContainer
  participant API as JourneyController
  participant JS as JourneyService
  participant CAT as ConfigCatalog
  participant DB as Database
  participant FL as Flowable
  participant TOK as StepTokenService
  U->>FE: Open the page with product PERSONAL_LOAN
  FE->>API: POST /api/v1/journeys
  API->>JS: start
  JS->>CAT: product(code)
  CAT-->>JS: ProductDef with processKey
  JS->>DB: insert sdui_journey, status ACTIVE
  JS->>FL: startProcessInstanceByKey(processKey, journeyId)
  Note over FL: Latest deployed process version is pinned for this instance
  FL-->>JS: first user task is active
  JS->>DB: save process instance id, audit START
  JS->>CAT: screen(product, task formKey)
  JS->>TOK: issue(journeyId, taskId)
  JS-->>FE: 201 with status SCREEN
  FE->>U: Render the screen
```

1. The host app mounts `JourneyContainer` with `productCode` (from `?product=`).
2. It calls `api.start({ productCode, channel, locale, context })`.
3. The backend creates the journey row and starts the Flowable process, using the journey id as business key.
4. The process runs to the first user task (`personalDetails`) and waits.
5. The backend loads the screen for its `formKey` (product override first, then shared), adds `taskId` and a signed `stepToken`.
6. The frontend renders it. `FormProvider` is keyed by `taskId`, so each task gets a fresh form state.

Failures: unknown product gives 404 `UNKNOWN_PRODUCT`. A missing screen file gives 500 (a config error that `ConfigLintTest` should catch).

---

## 3. Submit a valid screen

```mermaid
sequenceDiagram
  autonumber
  actor U as User
  participant UI as JourneyScreen
  participant API as JourneyController
  participant JS as JourneyService
  participant SAN as ScreenSanitizer
  participant VAL as ServerValidator
  participant DB as Database
  participant FL as Flowable
  participant CC as creditCheckDelegate
  participant DMN as DMN loanRouting
  U->>UI: Click Continue
  UI->>UI: Confirm dialog, then validateTree on visible fields
  UI->>API: POST submit with X-Step-Token and visible data
  API->>JS: submit
  JS->>JS: token valid and task still active, action allowed
  JS->>SAN: whitelist, check types, replace file metadata, clear hidden, recompute
  SAN-->>JS: candidate data
  JS->>VAL: validate candidate
  VAL-->>JS: no errors
  JS->>DB: save data and history, audit SUBMIT
  JS->>FL: complete task with routing variables
  FL->>CC: service task writes scoring.creditScore
  FL->>DMN: evaluate creditScore and selfEmployed
  DMN-->>FL: nextStep
  FL->>FL: gateway picks the next user task
  JS-->>UI: 200 with the next SCREEN
  UI->>U: Render the next screen
```

1. The primary button is a real submit button; the form's `onSubmit` dispatches the primary action.
2. If the action has `confirm`, a dialog opens first.
3. The client runs `validateTree` over **visible** components. Errors stop here and nothing is sent.
4. The client sends `{ actionId, target, data }` with `X-Step-Token`. `data` holds only visible, bound values.
5. The server checks the token (signature, expiry, journey, task) and that the task is **still active**, else 409.
6. The action id must be a `SUBMIT` or `NAVIGATE` action of this screen, else 400.
7. `ScreenSanitizer` builds the candidate data (table below).
8. `ServerValidator` checks every visible, enabled field. Errors go to flow 4.
9. The data is saved and the task key is pushed on the history list.
10. The product's `routingVariables` become small Flowable variables (for example `selfEmployed`).
11. `taskService.complete` runs the engine: credit check, DMN, gateway, next user task.
12. The backend renders the new task, or `COMPLETED`, or `PROCESSING`.

| `ScreenSanitizer` step | Effect |
|---|---|
| Whitelist | Only visible, bound fields of **this** screen are kept. Unknown keys such as `injected` are dropped. |
| Scalars stay scalars | Objects or huge strings in a text field are discarded |
| Files | Client file metadata is replaced by what the upload service stored for this journey. Unknown ids are dropped. |
| `clearWhenHidden` | Hidden fields with this flag are removed from stored data |
| Computed fields | `computed` rules are recalculated on the server. The client value is ignored. |
| Omitted optional fields | A field missing from the submit is removed from stored data |

Steps 5 to 12 run in **one database transaction**.

---

## 4. Submit with validation errors (422)

```mermaid
sequenceDiagram
  autonumber
  participant UI as JourneyScreen
  participant API as JourneyController
  participant JS as JourneyService
  participant VAL as ServerValidator
  participant FP as FormProvider
  UI->>API: POST submit with data that breaks a rule
  API->>JS: submit
  JS->>VAL: validate candidate
  VAL-->>JS: list of path and message errors
  JS->>JS: audit VALIDATION_FAILED, no Flowable call
  JS-->>API: same task, new stepToken, errors, submitted values
  API-->>UI: 422 with the JourneyResponse body
  UI->>FP: same taskId, so merge server state
  FP-->>UI: errors shown, typed values kept
```

1. The client usually catches mistakes first. A 422 means the server found something the client did not (cross-field rule, async validator, type or option check, or a tampered request).
2. The body is a normal `JourneyResponse` with `errors: [{ path, message }]`, the **same task** and a **new** step token.
3. `api/client.ts` treats a 422 with a body as a normal response.
4. `taskId` is unchanged, so `FormProvider` merges the data and errors into the existing state. The user keeps what they typed.

The task is **not** completed and nothing is saved in journey data (only an audit event).

---

## 5. Back navigation

```mermaid
sequenceDiagram
  autonumber
  actor U as User
  participant UI as JourneyScreen
  participant API as JourneyController
  participant JS as JourneyService
  participant FL as Flowable
  U->>UI: Click Back
  UI->>API: POST /journeys/id/back with taskId and X-Step-Token
  API->>JS: back
  JS->>JS: token and active task valid, meta.allowBack true, history not empty
  JS->>JS: pop the last task key from history
  JS->>FL: changeActivityState moveActivityIdTo(current, previous)
  JS-->>UI: SCREEN of the previous task with stored data
  UI->>U: Previous screen with entered values
```

`history_json` is the list of completed user tasks. On Back the server removes the last entry and moves the process
instance to it. Entered data is kept because it lives in `sdui_journey.data_json`. If `meta.allowBack` is false or the
history is empty, the server answers 400 `BACK_NOT_ALLOWED` and removes `BACK` actions from the screen it sends.

Limit: **service tasks that already ran are not undone**. Going back and forward again runs the credit check again.

---

## 6. Field interaction in the browser

```mermaid
sequenceDiagram
  autonumber
  actor U as User
  participant C as Component
  participant DC as DynamicComponent
  participant F as FormProvider
  participant R as Rule engine
  participant V as Validation
  U->>C: Type a value
  C->>DC: onChange(value)
  DC->>F: setValue(path, value)
  opt field was touched or has an error
    DC->>V: validateField
    DC->>F: setFieldError
  end
  F-->>DC: new values, components re-render
  DC->>R: visibleWhen, enabledWhen, requiredWhen, computed
  R-->>DC: hidden fields disappear, computed values are written
  U->>C: Leave the field
  C->>DC: onBlur
  DC->>F: touch(path)
  DC->>V: validateField
```

| Concern | Source of truth |
|---|---|
| Visible, enabled, read-only, required | The component's JsonLogic rules on the current values (`rules/state.ts`) |
| Options | `useDataSource` (static, API or data path) |
| Computed value | `computed` rule, written back with `setValue` when it changes |
| Hidden plus `clearWhenHidden` | Value removed when the field becomes hidden |
| `dependsOn` | Value removed when any listed path changes |

Inside a repeater, child paths are prefixed with the item path (`nominees.0.name`) and rules can use `$item` and `$index`.

---

## 7. Async field validation (PAN)

```mermaid
sequenceDiagram
  autonumber
  actor U as User
  participant DC as DynamicComponent
  participant API as JourneyController
  participant JS as JourneyService
  participant PV as pan-verify bean
  U->>DC: Leave the PAN field
  DC->>DC: Synchronous rules pass
  DC->>API: POST /journeys/id/validate with ref and value
  API->>JS: validateAsync
  JS->>PV: isValid(value)
  PV-->>API: valid true or false
  API-->>DC: result
  opt not valid
    DC->>DC: show the message from the screen JSON
  end
```

1. The screen declares `{ "rule": "async", "ref": "pan-verify", "message": "..." }`.
2. The client calls the backend only when the synchronous rules pass and the value is not empty.
3. The backend looks up a Spring bean **named exactly like the ref** that implements `AsyncValidator`. No bean gives 404 `UNKNOWN_VALIDATOR`.
4. The same validator runs again on every submit, so skipping the blur check does not help. An unknown validator or an exception counts as invalid.

---

## 8. Dependent dropdown

```mermaid
sequenceDiagram
  autonumber
  actor U as User
  participant C as Country select
  participant S as State select
  participant UD as useDataSource
  participant API as ReferenceController
  U->>C: Choose USA
  C->>S: value changes, dependsOn applicant.address.country
  S->>S: State value is cleared
  S->>UD: params country=US
  UD->>API: GET /api/v1/datasources/states?country=US
  API-->>UD: only the options whose country is US
  UD-->>S: options as value and label
```

1. `dataSource: { type: "api", ref: "states", params: { country: { var: "applicant.address.country" } } }`.
2. While a param is empty there is no request and the list is empty (the field's own `enabledWhen` disables it).
3. `datasources/states.json` has `filterBy: "country"`, so only matching options come back. A request without the parent returns an empty list.
4. The browser caches results per ref and params for `cacheTtlSec` (default 300 s). `REFRESH_DATASOURCE` clears the cache.

---

## 9. File upload

```mermaid
sequenceDiagram
  autonumber
  actor U as User
  participant FU as FileUpload
  participant API as JourneyController
  participant UP as UploadService
  participant SAN as ScreenSanitizer
  U->>FU: Choose a file
  FU->>FU: Check size and accept list locally
  FU->>API: POST /journeys/id/documents (multipart)
  API->>UP: store
  UP->>UP: Check size, read first bytes to detect PDF, PNG or JPEG
  UP-->>FU: metadata with id, name, size, type
  Note over FU,SAN: Later, on submit
  SAN->>UP: find(journeyId, fileId)
  UP-->>SAN: stored metadata, or nothing
  SAN->>SAN: replace client metadata, drop unknown ids
```

Allowed: PDF, PNG, JPEG, detected from content, up to 5 MB. Errors: 400 `EMPTY_FILE`, 413 `FILE_TOO_LARGE`,
415 `FILE_TYPE_NOT_ALLOWED`. A file id from another journey is unknown to this journey and is dropped.

---

## 10. Autosave and save draft

```mermaid
sequenceDiagram
  autonumber
  participant UI as JourneyScreen
  participant API as JourneyController
  participant JS as JourneyService
  participant DB as Database
  loop every meta.autosaveSec seconds
    UI->>API: PUT /journeys/id/draft with current values
    API->>JS: saveDraft
    JS->>JS: journey ACTIVE with an active task, whitelist current screen only
    JS->>DB: store merged data
    API-->>UI: 204 No Content
  end
```

Compared with submit: **no validation, no Flowable call, no step token**, same whitelist, same size limit (200,000 characters, else 413).
The "Save & continue later" button (`SAVE_DRAFT`) does the same and shows a success banner. Autosave failures are ignored silently.

---

## 11. Stale, replayed or forged step (409)

```mermaid
sequenceDiagram
  autonumber
  participant UI as JourneyScreen
  participant API as JourneyController
  participant JS as JourneyService
  UI->>API: submit for task A (double click or old tab)
  API->>JS: submit
  JS->>JS: token valid for A, but the active task is now B
  JS-->>UI: 409 STALE_STEP
  UI->>API: GET /journeys/id/current
  API-->>UI: SCREEN for task B
```

A request gets 409 when the token is missing, malformed, tampered, expired or for another journey or task; when the
task is no longer active; when the journey is completed; or when two requests collide (optimistic locking). The client
reacts to **any** 409 by loading `/current`.

---

## 12. Resume a journey

1. Open the host app with `?journeyId=<id>`.
2. `JourneyContainer` calls `api.current(journeyId)` instead of `start`.
3. The server renders the active task with stored data and a **new** step token. A finished journey returns `COMPLETED`.
4. A malformed or unknown id returns 404 `JOURNEY_NOT_FOUND`.

There is no authentication yet: anyone who has the journey id can resume it. See [SECURITY](SECURITY.md).

---

## 13. Processing (async) step

```mermaid
sequenceDiagram
  autonumber
  participant UI as JourneyContainer
  participant API as JourneyController
  participant JS as JourneyService
  participant FL as Flowable
  UI->>API: POST submit
  API->>JS: submit
  JS->>FL: complete task
  Note over FL: next element is an async service task, a job is queued
  JS-->>UI: status PROCESSING, pollAfterMs 1500
  loop until a screen or COMPLETED
    UI->>API: GET /journeys/id/current
    API-->>UI: PROCESSING, SCREEN or COMPLETED
  end
```

The shipped process has **no async step**, so you will not see `PROCESSING` unless you add `flowable:async="true"` to a
service task. The frontend shows a spinner while polling. Server-Sent Events are planned.

---

## 14. Completion and rejection

```mermaid
flowchart TD
  sub["Submit the last user task"] --> run["Process runs to the end event"]
  run --> none["No active task, no running process instance"]
  none --> done["status COMPLETED, audit COMPLETE"]
  done --> fe["JourneyContainer calls onComplete"]
  fe --> host["Host app shows the success message"]
```

Both the approved path (confirmation, then Finish) and the rejected path (rejected screen, then Close) end in
`COMPLETED`. The host app currently shows "Application submitted" for either. Distinguishing them is on the backlog.

---

## 15. How a screen is built

```mermaid
flowchart TD
  task["Active user task with formKey K"] --> chk{"products/P/screens/K.json exists?"}
  chk -->|"yes"| own["Product screen"]
  chk -->|"no"| shared["shared/screens/K.json"]
  own --> copy["Deep copy of the cached tree"]
  shared --> copy
  copy --> merge["data = screen data merged with stored journey data"]
  merge --> ids["add taskId and a fresh stepToken"]
  ids --> back{"allowBack and history not empty?"}
  back -->|"no"| strip["allowBack false, BACK actions removed"]
  back -->|"yes"| keep["unchanged"]
  strip --> out["Send to the client"]
  keep --> out
```

Ids are checked against strict patterns (`^[A-Z][A-Z0-9_]{1,63}$` for products, `^[a-z][a-z0-9-]{0,63}$` for screens
and data sources) before any file is read, so request input cannot reach another folder.

---

## 16. Mock mode

```mermaid
sequenceDiagram
  autonumber
  participant UI as JourneyContainer
  participant M as createMockApiClient
  UI->>M: start
  M-->>UI: SCREEN, first mock screen
  UI->>M: submit with data
  M-->>UI: SCREEN, next mock screen with remembered data
  UI->>M: submit on the last screen
  M-->>UI: COMPLETED
```

The mock serves `personal-details.json` and `review.json` from `apps/journey-web/src/mock`, in order. It does not
validate, route or check tokens, and **it drifts from the backend if you forget to update it**. Use it for UI work only.

---

## 17. Onboarding a new product

```mermaid
flowchart TD
  start["New product request"] --> reuse{"Reuse an existing BPMN process?"}
  reuse -->|"yes"| prod["Add products/CODE/product.json with the existing processKey"]
  reuse -->|"no"| bpmn["Add a BPMN under processes and a DMN under dmn if needed"]
  bpmn --> prod
  prod --> screens{"Any screen different?"}
  screens -->|"yes"| ov["Add products/CODE/screens/ID.json"]
  screens -->|"no"| lint
  ov --> lint["mvn test: ConfigLintTest and flow tests"]
  lint --> deploy["Deploy the backend"]
  deploy --> open["Open the app with ?product=CODE. No frontend change."]
```

Details: [ADDING_A_PRODUCT](ADDING_A_PRODUCT.md).
