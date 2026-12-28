# Adding a New Product (configuration only)

Goal: launch a product with **no frontend change**. The product `AUTO_LOAN` already does this: it reuses the personal-loan
process and overrides one screen. Use it as the template.

## Decision: which case are you in?

| Case | Work needed |
|---|---|
| A. Same flow, same screens, new name | `product.json` only |
| B. Same flow, a few different screens | A plus screen overrides |
| C. Different flow | A or B plus a new BPMN (and DMN), maybe new service tasks |
| D. A new kind of UI element | Add a component first: [ADDING_A_FEATURE](ADDING_A_FEATURE.md) |

## Steps (example: product `HOME_LOAN`)

### 1. Define the product

`BE:src/main/resources/products/HOME_LOAN/product.json`:

```json
{
  "code": "HOME_LOAN",
  "name": "Home Loan",
  "processKey": "personalLoanJourney",
  "routingVariables": {
    "selfEmployed": { "if": [ { "==": [ { "var": "applicant.employmentType" }, "SELF_EMPLOYED" ] }, 1, 0 ] }
  }
}
```

- `code`: capital letters, digits and `_`, starting with a letter (`^[A-Z][A-Z0-9_]{1,63}$`). The folder name must match.
- `processKey`: the `id` of a BPMN `<process>` (`personalLoanJourney` here).
- `routingVariables`: every variable your DMN or gateways read **except** those set by delegates.

### 2. Override screens that differ (optional)

Copy `shared/screens/review.json` to `products/HOME_LOAN/screens/review.json` and edit it. The file name must equal
the BPMN `formKey` and the `screenId` inside the file. A product screen replaces the **whole** shared screen
(there are no field-level overrides yet). Keep the `bind` paths the process and later screens depend on.

### 3. Add data sources (optional)

Create `datasources/<ref>.json` (lowercase, digits and `-`) and reference it with `dataSource.type: "api"`. See SCREEN_SCHEMA.

### 4. New flow (case C only)

1. Copy `processes/personal-loan-journey.bpmn20.xml`. Give the new `<process>` a **unique** `id` and a name.
2. For each user task set `flowable:formKey` to a screen id (shared or product).
3. Edit the gateways and service tasks. For a new decision table copy `dmn/loan-routing.dmn` and give the `<decision id>` a new
   unique id. Reference it in the business rule task through `decisionTableReferenceKey`.
4. Set `processKey` in `product.json` to the new process id.

### 5. Test

```bash
cd sdui-backend && mvn test
```

- `ConfigLintTest` checks every screen (unique ids, known types, `screenId` equals file name).
- **Known gap:** its `formKey` check looks for the screen only in `shared/screens/`. If your BPMN uses a screen that exists
  **only** in a product folder, that test fails even though the app works. Either also add a shared version, or extend the test
  to look in product folders (recommended).
- Add a test to `JourneyFlowTest` that starts your product and walks the main path (copy `secondProductRunsWithConfigurationOnly`
  and the happy-path test).

### 6. Run it

Start the backend and the frontend (full-stack mode) and open `http://localhost:5173/?product=HOME_LOAN`.
Or call the API: `POST /api/v1/journeys` with `{"productCode":"HOME_LOAN"}`.

### 7. Release

Deploy the backend. See [DEPLOYMENT](DEPLOYMENT.md) section 9. New journeys use the new screens. Running journeys keep the screens they started with (ADR-0002) and the BPMN version they started with.
A DMN is NOT pinned by Flowable: never edit a released decision. Give a changed decision a new id and point a new BPMN version at it (ADR-0008).

## Checklist

- [ ] `product.json` has a valid `code`, an existing `processKey`, and the routing variables the flow needs
- [ ] Every `formKey` in the process resolves to a product or shared screen
- [ ] Overridden screens keep the `bind` paths later steps need
- [ ] `mvn test` passes, including a new flow test
- [ ] The frontend needed no change (if it did, ask why)
- [ ] The business owner approved texts, rules and the DMN table
- [ ] The host application links to `?product=<CODE>` or passes `productCode` to `JourneyContainer`

## Frequently needed variations

| Need | How |
|---|---|
| Different thresholds in the DMN for one product | Use a separate decision table and process, or add an input (for example `productCode`) to the table |
| Different wording | Override the screen, or provide different frontend message keys |
| Different branding | `meta.theme` on the screen and a `.theme-<name>` block in `tokens.css` |
| A step that only some products have | Put it in a separate BPMN branch decided by a routing variable |
| Reuse a sub-journey (KYC) | Make it a BPMN call activity (not shipped yet) |
