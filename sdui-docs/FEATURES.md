# Features

Legend: ✅ implemented, ⚠ partial (see note), ⏳ planned, not implemented.
"Implemented" means the code exists in the generated baseline. It does not mean it has been verified; see the
checklist in [README](README.md).

## 1. Backend-driven journeys

| Feature | Status | Notes |
|---|---|---|
| Screens delivered as JSON by the backend | ✅ | |
| Flowable BPMN decides the next screen | ✅ | User task `formKey` is the screen id |
| DMN decision tables for routing | ✅ | `loan-routing.dmn` |
| Service tasks (credit check, submit) | ⚠ | Demo implementations to be replaced |
| Back navigation | ✅ | History list plus change-activity-state. Screen can disable it with `meta.allowBack: false`. |
| Save draft (button) and autosave (`meta.autosaveSec`) | ✅ | `PUT /draft`, whitelisted like submit, no validation |
| Resume a journey | ⚠ | `?journeyId=` in the URL and `GET /current` work, but there is no authentication |
| Async "processing" screen | ⚠ | Polling every 1.5 s, gives up after 60 s. A dead-lettered job turns the journey into `ERROR`. Server-Sent Events are planned. |
| Redirect response | ⚠ | Client supports `REDIRECT` with an allow-list. The backend does not produce it yet. |
| Rejected path ends the journey | ✅ | Status becomes `COMPLETED` . The response carries `outcome` (`APPROVED` or `REJECTED`) and the host app must branch on it (B8) |
| Reusable sub-processes (call activities) | ⏳ | Possible in BPMN, none shipped |

## 2. Products and genericity

| Feature | Status | Notes |
|---|---|---|
| Product defined by `product.json` | ✅ | `processKey`, `routingVariables` |
| Shared screen library | ✅ | `shared/screens/` |
| Per-product screen override | ✅ | Whole-screen replacement |
| Field-level override or inheritance | ⏳ | |
| Second product with zero frontend code | ⚠ | `AUTO_LOAN` overrides one screen and reuses the same process. It shows the mechanism, not a product with different fields or flow (A5) |
| Routing variables computed from data by JsonLogic | ✅ | e.g. `selfEmployed` |
| Product list endpoint | ✅ | `GET /api/v1/products` |
| Channel and locale per journey | ⚠ | Stored. Not yet used to pick screen variants. |
| Tenant, channel and A/B resolution order | ⏳ | |

## 3. UI components (34 types registered)

| Category | Types |
|---|---|
| Text input | `text`, `email`, `password` (show/hide), `phone`, `number`, `currency`, `masked` (mask pattern), `textarea` (counter), `otp` (resend with cooldown) |
| Selection | `dropdown`, `multiselect`, `radio` (list or card style), `checkbox` (rich label), `checkboxGroup`, `toggle`, `slider` |
| Date and time | `date`, `time`, `datetime` (relative limits such as `today-18y`) |
| Files | `file` (type and size checks, upload, remove, multiple) |
| Display | `heading`, `paragraph`, `richText` (sanitised HTML), `alert`, `divider`, `image`, `summary` (review card with formatted values) |
| Layout | `section`, `card`, `grid`, `tabs`, `accordion`, `repeater` (add and remove items, min and max) |
| Utility | `hidden` (carries computed values) |
| Plugins | Any custom type through `registerComponent` |

Not yet available: searchable select, date range, address autocomplete, camera or liveness capture, e-signature,
payment widget, map picker. ⏳

## 4. Component attributes

Every component supports the common attributes. The full list is in [SCREEN_SCHEMA](SCREEN_SCHEMA.md).

| Group | Attributes |
|---|---|
| Identity | `id`, `type`, `bind`, `testId`, `analyticsId` |
| Text | `label`, `placeholder`, `helpText`, `tooltip` |
| State | `required`, `disabled`, `readOnly`, `hidden` and the rule versions `requiredWhen`, `enabledWhen`, `readOnlyWhen`, `visibleWhen` |
| Behaviour | `defaultValue`, `computed`, `clearWhenHidden`, `dependsOn`, `dataSource` |
| Input | `mask`, `format`, `inputMode`, `autoComplete`, `sensitive` |
| Validation | `validations[]` with 17 rule types |
| Layout | `layout`: `colSpan` (responsive), `order`, `align`, `newRow`, `hideOn` |
| Style | `style`: `variant`, `size`, `fullWidth`, `className`, `labelPosition`, `prefix`, `suffix`, `icon` |
| Accessibility | `a11y`: `ariaLabel`, `ariaDescription`, `role`, `autoFocus`, `tabIndex` |
| Events | `events`: `onChange`, `onBlur`, `onFocus`, `onClick` lists of actions |
| Component-specific | `props` (see SCREEN_SCHEMA) |

Note: `style.icon`, `a11y.ariaDescription`, `a11y.role`, `events.onFocus` and `events.onClick` exist in the contract
but are not consumed by every component yet. ⚠

## 5. Dynamic behaviour

| Feature | Status |
|---|---|
| Conditional visibility, enabled, read-only, required (JsonLogic) | ✅ |
| Computed fields (for example EMI), recalculated on the server too | ✅ |
| Dependent dropdowns (`dataSource.params` with a rule value, plus `dependsOn`) | ✅ |
| Static, API and data-path option lists, with grouping | ✅ |
| Clear value when hidden | ✅ |
| Screen actions: `SUBMIT`, `NAVIGATE`, `BACK`, `SAVE_DRAFT`, `VALIDATE`, `SET_VALUE`, `CLEAR_VALUE`, `REFRESH_DATASOURCE`, `OPEN_URL`, `CANCEL`, `EXIT`, `CALL_API` | ✅ (client). Server handles `SUBMIT`, `NAVIGATE`, `CALL_API` (no handlers shipped). |
| Confirmation dialog before an action | ✅ |
| Action visible and enabled rules | ✅ |
| Repeaters with item-scoped rules (`$item`, `$index`) | ✅ |

## 6. Validation

| Feature | Status |
|---|---|
| Rule types: `required`, `minLength`, `maxLength`, `min`, `max`, `pattern`, `email`, `phone`, `minDate`, `maxDate`, `minItems`, `maxItems`, `fileType`, `fileSize`, `equalsField`, `custom`, `async` | ✅ (client and server) |
| Conditional rules (`when`) | ✅ |
| Validation on blur, then on change; whole screen on submit | ✅ |
| Error summary with links to fields, focus on first error | ✅ |
| Server re-validation with field errors (HTTP 422) | ✅ |
| Async validators by bean name, run on blur and again on submit | ✅ |
| Custom client-side validator registration (`registerValidator`) | ✅ (client only, remember to add it on the server) |
| Business validation through DMN and service tasks | ✅ |

## 7. Files

| Feature | Status |
|---|---|
| Upload endpoint, per-journey storage | ✅ |
| Type detected from file content (PDF, PNG, JPEG), not from the header | ✅ |
| Size limit (5 MB default) | ✅ |
| File metadata in a submit is replaced by what the server stored | ✅ |
| Malware scan, object storage | ⏳ |

## 8. Security

See [SECURITY](SECURITY.md) for the full list. Implemented: step token, field whitelist, fail-closed server rules,
no-store caching, sanitised rich text, redirect allow-list, strict config id patterns, upload sniffing,
`sensitive` fields excluded from autocomplete. Missing: authentication and authorisation, shared rate limiting (an in-app limit per instance exists),
persisted idempotency, malware scan, encryption of personal data at rest. ⏳

## 9. Platform qualities

| Feature | Status | Notes |
|---|---|---|
| Accessibility basics (labels, aria, focus, keyboard tabs, error summary) | ⚠ | Not audited with axe or screen readers |
| Theming with design tokens | ✅ | Sample `brand-b` theme |
| i18n with keys, defaults and parameters | ⚠ | Messages are bundled in the host app. Locale is fixed. |
| Responsive grid with five breakpoints | ✅ | `xs`, `sm`, `md`, `lg`, `xl` |
| Error boundary per component | ✅ | A broken component never breaks the screen |
| Unknown component fallback | ✅ | Hidden in production, visible hint in development |
| Audit trail | ✅ | `sdui_journey_event` |
| Mock API for frontend work | ✅ | `VITE_USE_MOCK` |
| Configuration lint in CI | ✅ | `ConfigLintTest` |
| Metrics, tracing, funnel analytics | ⏳ | |
| Studio and publish workflow | ⏳ | |
| Mobile renderer, back-office mode | ⏳ | |
