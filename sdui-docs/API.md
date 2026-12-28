# Journey API Reference

Base path: `/api/v1`. Bodies are JSON unless stated. Frontend client: `FE:packages/sdui-react/src/api/client.ts`.
Controllers: `BE:.../api/JourneyController.java` and `ReferenceController.java`.

> **There is no authentication yet.** A journey id (random UUID) is the only access key. Do not expose this API to
> untrusted networks before authentication is added. See [SECURITY](SECURITY.md).

## 1. Endpoints

| Method | Path | Purpose | Success |
|---|---|---|---|
| POST | `/journeys` | Start a journey | 201 + `Location` |
| GET | `/journeys/{id}/current` | Current screen (resume, reload) | 200 |
| POST | `/journeys/{id}/steps/{taskId}/submit` | Submit the screen, get the next one | 200, or 422 with field errors |
| POST | `/journeys/{id}/back` | Previous screen | 200 |
| POST | `/journeys/{id}/steps/{taskId}/actions/{actionId}` | Run a `CALL_API` action (extension point) | 200 |
| PUT | `/journeys/{id}/draft` | Save a draft | 204 |
| POST | `/journeys/{id}/validate` | Run an async validator | 200 |
| POST | `/journeys/{id}/documents` | Upload a file (multipart) | 200 |
| GET | `/datasources/{ref}?param=value` | Dropdown options | 200 |
| GET | `/products` | List products | 200 |
| GET | `/actuator/health` | Health (outside `/api/v1`) | 200 |

## 2. Headers

| Header | Direction | Meaning |
|---|---|---|
| `X-Step-Token` | request | **Required** on submit, back and action calls: the token of the screen you act on |
| `Authorization: Bearer ...` | request | Sent by the frontend if `sessionStorage.access_token` exists. **Ignored by the backend today.** |
| `Idempotency-Key` | request | Sent on submit, **ignored** today. Duplicate protection comes from the step token plus the active-task check. |
| `X-SDUI-Capabilities` | request | Sent by the frontend (registered component types), **ignored** today |
| `Cache-Control: no-store` | response | On journey endpoints (tokens and personal data) |

## 3. Response envelope

```json
{
  "status": "SCREEN",
  "screen": { },
  "errors": [ { "path": "applicant.fullName", "message": "Please enter your name" } ],
  "journey": { "id": "7d1f...", "stage": "personalDetails" },
  "pollAfterMs": null
}
```

Null fields are omitted.

| Status | Produced today | Meaning |
|---|---|---|
| `SCREEN` | yes | Render `screen`. With `errors` the HTTP status is 422. |
| `PROCESSING` | only with an async step | No screen yet. Call `/current` after `pollAfterMs`. |
| `COMPLETED` | yes | The journey is finished. `outcome` says `APPROVED` or `REJECTED`. |
| `ERROR` | yes, when a background job is dead-lettered | The journey cannot continue. Show `message`. |
| `REDIRECT` | no | Defined in the contract (the client handles it with an allow-list) but not produced |

`journey.stage` is the current user-task key, `PROCESSING` or `COMPLETED`.

Screen fields added by the server: `taskId`, `stepToken` (default lifetime 60 min), `data` (screen defaults merged with
stored data), `meta.allowBack` (false when no history), `meta.locale`, and `actions` without `BACK` when going back is not allowed.
All other attributes: [SCREEN_SCHEMA](SCREEN_SCHEMA.md).

## 4. Endpoint details

**POST `/journeys`** body `{ "productCode": "PERSONAL_LOAN", "channel": "WEB", "locale": "en-IN", "context": {} }`.
`productCode` is required. `channel` and `locale` accept letters, digits, `_`, `-` (max 32), else defaults `WEB` and `en-IN`.
`context` is accepted and unused. Errors: 400 `BAD_REQUEST`, 404 `UNKNOWN_PRODUCT`.

**GET `/journeys/{id}/current`** returns the active screen, `PROCESSING` or `COMPLETED`. Error: 404 `JOURNEY_NOT_FOUND`.

**POST `.../steps/{taskId}/submit`** body `{ "actionId": "next", "target": null, "data": { ... } }`.
`actionId` must be a `SUBMIT` or `NAVIGATE` action on the current screen. `data` max 200,000 characters.

| HTTP | Body | When |
|---|---|---|
| 200 | `SCREEN`, `PROCESSING` or `COMPLETED` | Accepted, task completed |
| 422 | `SCREEN` of the same task with `errors` and the submitted values | Validation failed |
| 400 `UNKNOWN_ACTION` | error | Action not on this screen or of another type |
| 409 `STALE_STEP` | error | Bad token, task no longer active, concurrent update |
| 413 `DATA_TOO_LARGE` | error | Payload too large |

**POST `/journeys/{id}/back`** body `{ "taskId": "<current task id>" }`, header `X-Step-Token`. Errors: 400 `BACK_NOT_ALLOWED`, 409.

**POST `.../actions/{actionId}`** for `CALL_API` actions (for example "resend OTP"). No handlers ship today: it writes an audit
event and returns the current screen. Add logic in `JourneyService.action` ([ADDING_A_FEATURE](ADDING_A_FEATURE.md)).

**PUT `/journeys/{id}/draft`** body `{ "data": { ... } }`, returns 204. No token, no validation. Errors: 409 (journey finished), 413.

**POST `/journeys/{id}/validate`** body `{ "ref": "pan-verify", "value": "ABCDE1234F", "data": {} }`, returns `{ "valid": true }`.
Errors: 404 `UNKNOWN_VALIDATOR`, 404 `JOURNEY_NOT_FOUND`.

**POST `/journeys/{id}/documents`** multipart `file` plus optional `documentType`. Returns
`{ "id": "...", "name": "id.pdf", "size": 13, "type": "application/pdf", "documentType": "ID_PROOF" }`.
Errors: 400 `EMPTY_FILE`, 413 `FILE_TOO_LARGE`, 415 `FILE_TYPE_NOT_ALLOWED`.

**GET `/datasources/{ref}`** query params match the data source's `filterBy` field. `/datasources/states?country=IN` returns
the Indian states. Cacheable for 5 minutes. Error: 404 `UNKNOWN_DATASOURCE`.

**GET `/products`** returns `[{ "code": "AUTO_LOAN", "name": "Auto Loan" }, { "code": "PERSONAL_LOAN", "name": "Personal Loan" }]`.

## 5. Errors

```json
{ "code": "STALE_STEP", "message": "This step is no longer current. Please reload." }
```

| HTTP | `code` | Client behaviour |
|---|---|---|
| 400 | `BAD_REQUEST`, `UNKNOWN_ACTION`, `BACK_NOT_ALLOWED`, `EMPTY_FILE` | Generic or upload error |
| 404 | `JOURNEY_NOT_FOUND`, `UNKNOWN_PRODUCT`, `UNKNOWN_SCREEN`, `UNKNOWN_DATASOURCE`, `UNKNOWN_VALIDATOR` | Error |
| 409 | `STALE_STEP` | **Reload `/current`** |
| 413 | `DATA_TOO_LARGE`, `FILE_TOO_LARGE` | Error |
| 415 | `FILE_TYPE_NOT_ALLOWED` | Upload error |
| 422 | (journey response) | Merge errors into the form |
| 500 | `INTERNAL_ERROR` | Generic error. Details only in the server log. |

Spring MVC's own errors (unknown URL, wrong method) keep their status with `code` `HTTP_<status>`.

## 6. A whole journey with curl

Needs `curl` and `jq`, and a running backend.

```bash
BASE=http://localhost:8080/api/v1

RESP=$(curl -s -X POST $BASE/journeys -H 'Content-Type: application/json' -d '{"productCode":"PERSONAL_LOAN"}')
JID=$(echo "$RESP" | jq -r .journey.id)
TASK=$(echo "$RESP" | jq -r .screen.taskId)
TOKEN=$(echo "$RESP" | jq -r .screen.stepToken)

printf '%%PDF-1.4 demo' > id.pdf                       # content must really start with %PDF
FILE=$(curl -s -F file=@id.pdf -F documentType=ID_PROOF $BASE/journeys/$JID/documents)

BODY=$(jq -n --argjson f "$FILE" '{
  actionId: "next",
  data: {
    applicant: { fullName: "Asha Rao", dob: "1990-05-10", mobile: "9876543210", pan: "ABCDE1234F",
                 address: { country: "IN", state: "KA" }, employmentType: "SALARIED",
                 companyName: "Acme", monthlyIncome: 40000 },
    loan: { amount: 200000, tenure: 36 },
    nominees: [ { name: "Ravi", share: 100 } ],
    documents: { idProof: $f },
    consents: { terms: true } } }')
NEXT=$(curl -s -X POST "$BASE/journeys/$JID/steps/$TASK/submit" -H "X-Step-Token: $TOKEN" \
  -H 'Content-Type: application/json' -d "$BODY")
echo "$NEXT" | jq '{status, screen: .screen.screenId, score: .screen.data.scoring.creditScore, emi: .screen.data.loan.emi}'

TASK=$(echo "$NEXT" | jq -r .screen.taskId); TOKEN=$(echo "$NEXT" | jq -r .screen.stepToken)
CONF=$(curl -s -X POST "$BASE/journeys/$JID/steps/$TASK/submit" -H "X-Step-Token: $TOKEN" \
  -H 'Content-Type: application/json' -d '{"actionId":"submit","data":{}}')
echo "$CONF" | jq -r '.screen.data.application.ref'        # APP-XXXXXXXX
TASK=$(echo "$CONF" | jq -r .screen.taskId); TOKEN=$(echo "$CONF" | jq -r .screen.stepToken)
curl -s -X POST "$BASE/journeys/$JID/steps/$TASK/submit" -H "X-Step-Token: $TOKEN" \
  -H 'Content-Type: application/json' -d '{"actionId":"finish","data":{}}' | jq .status     # "COMPLETED"
```

More recipes (422, 409, back, rejection) are in [TESTING](TESTING.md).

## 7. Compatibility rules

- Adding optional response fields is safe. Clients ignore unknown fields.
- Do not rename `status` values, error codes, `bind` paths of released screens, or `X-Step-Token` without a versioned API.
- A new component type must exist in the client registry before a screen uses it.
- The TypeScript contract is `FE:packages/sdui-react/src/schema/types.ts`; the Java mirror is `BE:.../api/Dto.java`. Change both together.
