# Validation and Rules

Rules are written once as JSON and evaluated by **both** the browser (`json-logic-js`) and the server (`json-logic-java`).
The server result is the one that counts.

## 1. The four validation levels

| Level | Where | Examples | How you write it |
|---|---|---|---|
| 1. Field | Client and server | required, length, range, pattern, email, date range, file type and size | `validations` entry or `required` |
| 2. Cross-field | Client and server | loan at most 20x income, shares total 100 | `custom` rule with JsonLogic |
| 3. Async or remote | Server (client triggers on blur, server repeats on submit) | PAN verification | `async` rule plus a Java bean |
| 4. Business | Server only | eligibility, credit score | DMN table and Flowable service tasks |

## 2. Rule types

Each entry looks like `{ "rule": "min", "value": 15000, "message": "Minimum income is 15,000", "when": <expression> }`.
`when` (optional) applies the rule only when the expression is true.

| Rule | Uses | Valid when |
|---|---|---|
| `required` | (message only) | The field is not empty. Empty means null, `""`, `false` or `[]`. |
| `minLength`, `maxLength` | `value` | Text length is within the limit |
| `min`, `max` | `value` | Number is within the limit |
| `pattern` | `value` (regex) | The regex is found in the text |
| `email` | | Looks like an email address |
| `phone` | `value` (regex, optional) | Matches the regex (default: 7 to 15 digits, optional `+`) |
| `minDate`, `maxDate` | `value` (`today-18y`, ISO date) | Text comparison of ISO dates |
| `minItems`, `maxItems` | `value` | List size is within the limit (used on repeaters) |
| `fileType` | `value` (accept list) | Every file matches (`.pdf`, `image/*`, `application/pdf`) |
| `fileSize` | `value` (MB) | Every file is at most this size |
| `equalsField` | `field` (path) | Equals another field (confirm password) |
| `custom` | `expr` (JsonLogic) | The expression is truthy |
| `async` | `ref` (bean name) | The server bean says valid |

Only the **first failing** rule of a field is reported. `required` is checked first, and a rule other than `required` is skipped
when the field is empty (so an optional empty field is valid).

A field is required when `requiredWhen` is true, or when it is statically `required: true`, or when it has a `required` rule
(and `requiredWhen` is absent). Hidden and disabled fields are **not validated**.

## 3. When validation runs

| Moment | Client | Server |
|---|---|---|
| On blur | Field rules, then async validator | |
| On change | Field rules, once the field was touched or has an error | |
| On submit | The whole screen over visible and enabled fields | The whole screen again, plus type and option checks, plus async validators |
| Draft save | none | none (whitelist only) |

## 4. JsonLogic quick reference

An expression is a JSON object with one operator: `{ "<operator>": [arguments] }`. `{ "var": "a.b" }` reads a form value.

```json
{ "==": [ { "var": "applicant.employmentType" }, "SALARIED" ] }
{ "and": [ { ">=": [ { "var": "loan.amount" }, 50000 ] }, { "!!": [ { "var": "applicant.pan" } ] } ] }
{ "<=": [ { "var": "loan.amount" }, { "*": [ { "var": "applicant.monthlyIncome" }, 20 ] } ] }
{ "if": [ { "==": [ { "var": "x" }, "A" ] }, 1, 0 ] }
```

Standard operators: `==`, `!=`, `===`, `>`, `>=`, `<`, `<=`, `!`, `!!`, `and`, `or`, `if`, `+`, `-`, `*`, `/`, `%`, `min`, `max`,
`in`, `cat`, `map`, `filter`, `reduce`, `all`, `none`, `some`, `merge`. Reference: https://jsonlogic.com/operations.html.

Inside a **repeater** child rule, `{ "var": "$item.share" }` is the current item and `{ "var": "$index" }` its position.
Inside `reduce`, use `accumulator` and `current`:

```json
{ "==": [ { "reduce": [ { "var": "nominees" }, { "+": [ { "var": "accumulator" }, { "var": "current.share" } ] }, 0 ] }, 100 ] }
```

## 5. Custom operators (must exist in both engines)

| Operator | Arguments | Result |
|---|---|---|
| `ageFrom` | date text | Whole years since the date (0 when invalid) |
| `today` | none | Today's date, `YYYY-MM-DD` |
| `date` | `today`, `today-18y`, `today+30d`, `today+3m`, or an ISO date | The resolved date |
| `regex` | value, pattern | True when the pattern is found |
| `len` | text or list | Length (0 for anything else) |
| `empty` | value | True for null, `""`, `false`, `[]` |
| `round` | number, digits | Rounded number (half up on the server) |
| `emi` | principal, annual rate in percent, months | Monthly instalment, rounded to a whole number |

Implementations: `FE:packages/sdui-react/src/rules/ruleEngine.ts` and `BE:.../rules/Rules.java`. Shared test cases:
`BE:src/test/resources/rule-vectors.json`.

## 6. Differences between client and server to be aware of

| Topic | Client | Server |
|---|---|---|
| A rule that cannot be evaluated | Visibility and state rules use a permissive fallback and log a warning. A `custom` validation rule counts as **invalid** (R3). | A `custom` validation rule counts as **invalid** (fail closed). Visibility and state rules use the same fallback as the client. |
| Numbers | JavaScript numbers | Doubles. Whole results are written back as integers. |
| Type and option checks | none | Numeric components must hold numbers. Choice components with static options must hold one of them. |
| Date comparison | ISO text | Parsed and compared as dates. A malformed date or a missing limit is invalid (R9). `today` uses the server default time zone: not configurable yet. |
| Format checks | `email` and `phone` components get a default check when the screen has no explicit rule (R4) | The same default checks, plus a format check for `date`, `time` and `datetime` values || `custom` validators registered with `registerValidator` | Work | **Do not exist**. Add the same logic on the server. |

## 7. Computed fields

```json
{ "id": "emi", "type": "hidden", "bind": "loan.emi",
  "computed": { "emi": [ { "var": "loan.amount" }, 12.5, { "var": "loan.tenure" } ] } }
```

The client writes the value live so users see it. The server **recalculates it on submit and ignores the client value**, so a
tampered value cannot be stored. Use the same expression for display and for the server; never trust a displayed amount.

## 8. Writing an async validator

```java
@Component("pan-verify")                      // the bean name is the "ref" used in the screen
public class PanVerifier implements AsyncValidator {
  public boolean isValid(JsonNode value) { /* call the real service */ }
}
```

```json
{ "rule": "async", "ref": "pan-verify", "message": "PAN could not be verified" }
```

Return `false` or throw to reject. Keep it fast (it runs on blur and again on submit). Add rate limiting before calling
paid or slow external services.

## 9. Business rules with DMN

Routing decisions belong in `BE:src/main/resources/dmn/*.dmn` (FIRST hit policy in the demo). The demo table reads the process
variables `creditScore` and `selfEmployed` and outputs `nextStep` (`REJECT`, `REVIEW`, `BUSINESS`). A gateway in the BPMN
branches on `nextStep`. To add an input to a table, make sure a delegate or `routingVariables` sets that variable.

Product `routingVariables` are JsonLogic expressions over the journey data:

```json
{ "routingVariables": { "selfEmployed": { "if": [ { "==": [ { "var": "applicant.employmentType" }, "SELF_EMPLOYED" ] }, 1, 0 ] } } }
```

Keep Flowable variables small and numeric or text. Large data stays in `sdui_journey.data_json`.
