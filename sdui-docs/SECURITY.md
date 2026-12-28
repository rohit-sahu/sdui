# Security

> **Update:** OIDC resource-server authentication and journey ownership now exist in the code (S1, S2, see ADR-0007), but they are unverified until CI is green and the stack has been run once with Keycloak. Gaps 1, 2 and 8 below are addressed by that change. The remaining gaps still apply.

> **The baseline has no authentication or authorisation.** It is suitable for a trusted development network only.
> Fix the P0 gaps in section 4 before any real user data enters the system.

## 1. Principles

- Never trust the client. Everything the browser checks is checked again on the server.
- Configuration (screens, rules) is data from **us**. Only JsonLogic and fixed component types run: no scripts, no `eval`.
- The server decides what may be stored (the screen's own fields), what comes next (Flowable) and what is valid.

## 2. Controls that exist

| Control | Where | Protects against |
|---|---|---|
| Signed step token bound to journey and task, with expiry (HMAC-SHA256, constant-time compare) | `StepTokenService` | Skipping steps, replaying old steps, acting on another journey |
| "Task must still be the active task" check | `JourneyService.requireCurrentTask` | Double submit, stale tabs, replay |
| Action must be declared on the current screen and be `SUBMIT` or `NAVIGATE`; `validate:false` comes only from config | `JourneyService.submit` | Forged actions, skipping validation |
| Field whitelist by screen definition, scalar-only values, size limits | `ScreenSanitizer` | Mass assignment, injection of unexpected keys, oversized payloads |
| Server-side recalculation of `computed` fields | `ScreenSanitizer` | Tampered amounts or scores |
| Server re-validation, fail-closed `custom` rules and async validators | `ServerValidator` | Client bypass |
| File type from content, size limit, per-journey folder, ids checked, client file metadata replaced | `UploadService`, `ScreenSanitizer` | Disguised files, path traversal, claiming another journey's file |
| Strict id patterns for products, screens, data sources, journeys and files | `ConfigCatalog`, `JourneyStore`, `UploadService` | Path traversal and probing |
| Journey data in our table, not in process variables | `JourneyStore` | Personal data scattered across Flowable tables |
| `Cache-Control: no-store` on journey responses | `JourneyController` | Tokens and personal data in caches |
| Generic error bodies, details only in logs | `ApiExceptionHandler` | Information leakage |
| HTML sanitised with DOMPurify, rich labels only through `SafeHtml` | `FE:ui/display` | Cross-site scripting through config text |
| Redirect allow-list in the client | `JourneyContainer` | Open redirects |
| `sensitive` fields: no autocomplete, `data-sensitive` marker | `TextInput`, `a11y.ts` | Browser autofill leakage, session-replay capture |
| `channel` and `locale` restricted to a safe pattern | `JourneyService` | Log or data injection |
| Audit events without form data | `AuditService` | Personal data in the audit table |
| CORS limited to configured origins | `WebConfig` | Cross-origin calls from other sites |
| Optimistic locking on journeys | `JourneyEntity.@Version` | Lost updates |
| Per-client rate limit on start, validate, upload and action. Off in development, on in the deployed profile (unverified) | `RateLimitFilter` | Spam and cost abuse. Per instance only. |
| Hardening headers on API responses, CSP and headers on the frontend (unverified) | `SecurityHeadersFilter`, `nginx.conf` | Content sniffing, framing, script injection |
| Refuses the development step-token secret in stage, prod and deployed (unverified) | `SecretGuard` | Forgeable tokens in production |
| Correlation id in logs and `X-Request-Id` (unverified) | `CorrelationIdFilter` | Untraceable incidents |

## 3. Trust boundaries

```mermaid
flowchart LR
  subgraph untrusted["Untrusted"]
    B["Browser: client rules are convenience only"]
  end
  subgraph trusted["Trusted"]
    API["Journey API"]
    CFG["Screens and rules in the jar"]
    FL["Flowable"]
    DB[("Database")]
  end
  B -->|"token, whitelisted data"| API
  CFG --> API
  API --> FL
  API --> DB
```

## 4. Known gaps (do these before real users)

> The current, authoritative list is [KNOWN_GAPS](KNOWN_GAPS.md). This table is an older summary and its numbers differ from the register IDs.

| # | Gap | Impact | Fix |
|---|---|---|---|
| 1 | **No authentication or ownership check.** `GET /current` returns a screen with a fresh step token to anyone who has the journey id. `/draft`, `/validate` and `/documents` need only the id. | Anyone with an id can read or change a journey | OIDC (for example Spring Security resource server). Bind journeys to a subject. Check ownership in `JourneyStore.require`. For anonymous journeys issue a signed journey-scoped token at start. |
| 2 | Journey ids are the only secret | Ids leak through URLs (`?journeyId=`), logs and referrers | Move to authenticated ownership, keep ids out of URLs and logs |
| 3 | No rate limiting | Brute force, spam, SMS or cost abuse, upload floods | Gateway or filter limits on `/journeys`, `/validate`, `/documents`, and on any `CALL_API` handler |
| 4 | No malware scan on uploads. Local disk storage. | Hostile files, multi-instance breakage | Scan before accepting, move to object storage, serve downloads with `Content-Disposition` and a safe type |
| 5 | Personal data stored in clear text (`data_json`, upload files) | Breach impact | Encrypt at rest (disk or column), define retention and deletion |
| 6 | Idempotency key not stored | Safe today because of the token check, but external side effects in delegates could repeat on retries | Persist keys, or make delegates idempotent |
| 7 | Default development step-token secret | Forgeable tokens if it reaches production | Require `SDUI_STEP_TOKEN_SECRET` from a secret store (the app already refuses secrets shorter than 32 characters) |
| 8 | Only an `Authorization` header is sent by the frontend, never validated | False sense of security | Validate it (gap 1) |
| 9 | No security headers (CSP and others) | XSS and clickjacking hardening missing | Add at nginx or the ingress |
| 10 | Public `/products`, `/datasources` | Information disclosure (small) | Restrict if product lists are confidential |
| 11 | Dependency and image scanning not set up | Known vulnerabilities | Add Dependabot or Renovate, an OWASP dependency check and container scanning to CI |
| 12 | No step-up protection for sensitive steps | | Add an OTP or re-authentication step to the BPMN before final submit |

## 5. Threat summary

| Threat | Mitigation today | Remaining |
|---|---|---|
| Edit the request to skip a step | Token plus active-task check | none |
| Submit extra or hidden fields | Whitelist | none |
| Change a computed amount | Server recalculation | none |
| Skip client validation | Server validation | none |
| Read or change someone else's journey | Random UUID only | **Gap 1** |
| Upload a hostile file | Type sniffing, size limit | Malware scan, storage |
| Script injection through rich text | DOMPurify | CSP |
| Flood the API | none | **Gap 3** |
| Steal tokens from caches | `no-store` | TLS must be enforced at the edge |

## 6. Handling personal data

- Treat `data_json`, upload files and logs as personal data. Do not log request bodies.
- Mark sensitive fields with `"sensitive": true` in screens, and mask them in analytics and session replay.
- Define retention: delete abandoned journeys and uploads after a set period. Flowable history needs its own clean-up job.
- The audit table holds only event types, task keys and short details. Keep it that way.

## 7. Reporting and review

Run a threat-model review whenever a new integration, endpoint or file type is added. Treat any change to `ScreenSanitizer`,
`ServerValidator`, `StepTokenService` or `JourneyService` as security-sensitive: two reviewers and tests for the bypass case.
