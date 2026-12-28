# Testing

## 1. What exists

| Where | Test | Covers |
|---|---|---|
| FE | `src/validation/validation.test.ts` | Hidden fields skipped, repeater validation, conditional required, submit whitelist |
| FE | `src/rules/ruleEngine.test.ts` | `emi`, `ageFrom`, rule fallback |
| BE | `RulesTest` | Custom operators, relative dates, **shared vectors** |
| BE | `ValidationTest` | Server validation, whitelist, clear when hidden, computed recalculation, type and option checks |
| BE | `StepTokenServiceTest` | Valid token, wrong task or journey, tampered, missing |
| BE | `ConfigLintTest` | Screen JSON well formed, unique ids, known types, BPMN `formKey` has a shared screen |
| BE | `JourneyFlowTest` | End to end on H2: happy path, 422, DMN rejection, self-employed route, back, forged and replayed token, second product, data source |

Not yet present: component tests, Storybook, Playwright end-to-end, axe accessibility checks, load tests, contract tests. See the backlog in [PROJECT_PLAN](PROJECT_PLAN.md).

## 2. Run tests

```bash
cd sdui-platform && pnpm typecheck && pnpm test
cd sdui-backend  && mvn test
mvn -Dtest=ValidationTest test                       # one class
mvn -Dtest=JourneyFlowTest#happyPathRoutesThroughReviewAndCompletes test
```

If `JourneyFlowTest` fails, run it alone and read the first exception. DMN or Flowable wiring problems show up here first
(see [TROUBLESHOOTING](TROUBLESHOOTING.md)).

## 3. Manual API recipes

Set up once (full backend running, `curl` and `jq` installed):

```bash
BASE=http://localhost:8080/api/v1
RESP=$(curl -s -X POST $BASE/journeys -H 'Content-Type: application/json' -d '{"productCode":"PERSONAL_LOAN"}')
JID=$(echo "$RESP" | jq -r .journey.id); TASK=$(echo "$RESP" | jq -r .screen.taskId); TOKEN=$(echo "$RESP" | jq -r .screen.stepToken)
```

| Recipe | Command | Expect |
|---|---|---|
| 422 field errors | `curl -s -o /dev/null -w '%{http_code}' -X POST $BASE/journeys/$JID/steps/$TASK/submit -H "X-Step-Token: $TOKEN" -H 'Content-Type: application/json' -d '{"actionId":"next","data":{}}'` | `422` |
| See the errors | same call without `-o`, pipe to `jq '.errors'` | list of `{path, message}` |
| Forged token | same call with `-H "X-Step-Token: bogus"` | `409` |
| Unknown action | `-d '{"actionId":"hack","data":{}}'` | `400` |
| Mass assignment dropped | submit valid data plus `"injected":{"evil":true}` | next screen's `data` has no `injected` |
| Client-computed EMI ignored | submit `"loan":{"amount":200000,"tenure":36,"emi":1}` | `loan.emi` in the next screen is about 6700 |
| Rejection path | valid data with `monthlyIncome: 15000` | next `screenId` is `rejected` |
| Self-employed path | valid data with `employmentType: "SELF_EMPLOYED"`, income 40000 | next `screenId` is `business-details` |
| Back | `curl -s -X POST $BASE/journeys/$JID/back -H "X-Step-Token: $T" -H 'Content-Type: application/json' -d '{"taskId":"<current task>"}'` | previous screen with data |
| Replay | submit the old task id again after moving on | `409` |
| Bad upload | upload a text file renamed `.pdf` | `415` |
| Unknown product | `POST /journeys` with `{"productCode":"NOPE"}` | `404` |
| Dependent data | `curl -s "$BASE/datasources/states?country=US"` | 2 states. Without `country`: `[]`. |

The full submit body is in [API](API.md) section 6.

## 4. Writing tests

**Backend validation test** (copy the style of `ValidationTest`):

```java
@Test
void phoneMustBeTenDigits() throws Exception {
  JsonNode defs = json("[{\"id\":\"m\",\"type\":\"phone\",\"bind\":\"m\",\"validations\":[{\"rule\":\"phone\",\"value\":\"^[6-9][0-9]{9}$\",\"message\":\"bad\"}]}]");
  assertTrue(hasError(validator.validate(defs, json("{\"m\":\"123\"}")), "m"));
  assertTrue(validator.validate(defs, json("{\"m\":\"9876543210\"}")).isEmpty());
}
```

**Backend flow test:** use the helpers in `JourneyFlowTest` (`start`, `post`, `submitDetails`, `upload`). Assert on `screen.screenId`, `screen.data` and status codes.

**Frontend validation test:**

```ts
import { validateTree } from './index';
it('rejects a short name', () => {
  const defs = [{ id: 'n', type: 'text', bind: 'name', validations: [{ rule: 'minLength', value: 3, message: 'short' }] }];
  expect(validateTree(defs as any, { name: 'ab' }).name).toBeDefined();
});
```

**Component test** (not set up yet): add `@testing-library/react` and the `jsdom` environment (already configured), render the component inside
`I18nProvider`, `RuntimeProvider` and `FormProvider`, and assert on `aria-invalid`, labels and `onChange`.

## 5. Test data

| Case | Values |
|---|---|
| Valid PAN | `ABCDE1234F` |
| Invalid PAN | `12345` |
| Valid mobile | `9876543210` |
| Score 600 (review) | `monthlyIncome: 40000` |
| Score below 500 (rejected) | `monthlyIncome: 15000` to `19999` |
| Self-employed | `employmentType: "SELF_EMPLOYED"` |
| Valid PDF for upload | a file whose first bytes are `%PDF` |
| Date of birth for 18+ | any date before `today-18y` |

## 6. Run the shared rule vectors on the frontend

`BE:src/test/resources/rule-vectors.json` holds cases that must give the same result on both engines. The backend runs them in
`RulesTest`. Run them on the frontend too, so drift is caught. Add `FE:packages/sdui-react/src/rules/ruleVectors.test.ts`:

```ts
import { readFileSync } from 'node:fs';
import { describe, expect, it } from 'vitest';
import jsonLogic from 'json-logic-js';
import './ruleEngine';                                   // registers the custom operators

const file = process.env.SDUI_RULE_VECTORS
  ?? new URL('../../../../../sdui-backend/src/test/resources/rule-vectors.json', import.meta.url).pathname;
const vectors = JSON.parse(readFileSync(file, 'utf8')) as Array<{ name: string; rule: any; data: any; expected: any }>;

describe('shared rule vectors', () => {
  for (const v of vectors) {
    it(v.name, () => {
      const actual = jsonLogic.apply(v.rule, v.data);
      typeof v.expected === 'number'
        ? expect(actual).toBeCloseTo(v.expected, 9)
        : expect(actual).toEqual(v.expected);
    });
  }
});
```

The relative path assumes both repositories sit side by side. Otherwise set `SDUI_RULE_VECTORS`. In CI, check out both
repositories or copy the file into the frontend repository. Any case that fails on one engine only is a parity bug: fix the
engine, not the vector (unless the vector is wrong).

## 7. Manual test checklist (before a release)

- [ ] Happy path, rejection path and self-employed path in the browser
- [ ] Empty submit shows the error summary and focuses the first invalid field
- [ ] Back keeps the entered data. Reloading the page with `?journeyId=` resumes.
- [ ] Two tabs on one journey: the stale tab recovers on its own
- [ ] Upload: a valid PDF works, a renamed text file is rejected, a file over 5 MB is rejected
- [ ] Country change clears and reloads State
- [ ] Keyboard only: you can complete the form (Tab, Space, Enter, arrow keys on tabs)
- [ ] Screen reader: errors are announced, the new screen title is announced
- [ ] Narrow window (about 360 px) and wide window: layout adapts
- [ ] Second product loads with no frontend change
- [ ] Browser console is free of errors and warnings you did not expect

## 8. Test strategy for the next phase

| Layer | Add |
|---|---|
| Config | JSON Schema validation of screens in CI, and a lint that resolves product-only `formKey` screens |
| Components | React Testing Library tests and Storybook stories for every state (default, error, disabled, read-only, loading) |
| Accessibility | axe checks per story and in Playwright |
| End to end | Playwright against the full stack for the three paths |
| Contract | Check that `types.ts` and `Dto.java` agree (generate one from a shared JSON Schema) |
| Performance | k6 or Gatling on start and submit. Target p95 under 300 ms without slow integrations. |
| Security | Automated checks for 409/422 behaviour, an OWASP ZAP scan, a dependency scan in CI |
