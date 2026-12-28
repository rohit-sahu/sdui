# Adding a Feature

Find your case, follow the steps, and finish with the common checklist at the end.

| I want to add | Section |
|---|---|
| A new UI component type | 1 |
| A new attribute to an existing component | 2 |
| A new validation rule type | 3 |
| A new rule operator | 4 |
| A remote validator (call another system on blur) | 5 |
| A new service task (integration, scoring, notification) | 6 |
| A new action (for example "resend OTP") | 7 |
| A new API endpoint | 8 |
| A new language or theme | 9 |

## 1. A new UI component type

Example: a `rating` component.

1. **Create the component** `FE:packages/sdui-react/src/ui/inputs/Rating.tsx`:

```tsx
import type { RendererProps } from '../../registry/types';
import { FieldWrapper } from '../shared/FieldWrapper';
import { controlA11y } from '../shared/a11y';
import { fieldId } from '../../utils';

export function Rating(p: RendererProps) {
  const id = fieldId(p.path ?? p.def.id);
  const max = Number(p.def.props?.max ?? 5);
  return (
    <FieldWrapper id={id} field={p}>
      <input type="number" {...controlA11y(p, id)} className="sdui-input" min={1} max={max}
        value={p.value ?? ''} disabled={p.disabled} readOnly={p.readOnly}
        onChange={(e) => p.onChange(e.target.value === '' ? undefined : Number(e.target.value))}
        onBlur={p.onBlur} />
    </FieldWrapper>
  );
}
```

   Use `FieldWrapper` for label, help, tooltip and error text. Spread `controlA11y` on the control. Use only theme classes
   and CSS variables from `tokens.css`, and put all text through `p.t(...)`.
2. **Register it**: add `rating: Rating` in `registry/registerDefaults.ts` (or call `registerComponent('rating', Rating)` in
   the host app for a product-specific plugin).
3. **Add the name to the type list** in `schema/types.ts` (`CoreComponentType`) if it is a core component.
4. **Tell the backend about it**: add `"rating"` to the `TYPES` set in `BE:src/test/java/.../config/ConfigLintTest.java`.
   If the component holds numbers, add it to `NUMERIC_TYPES` in `ServerValidator`. If it holds one of a fixed list,
   add it to `OPTION_TYPES`. If the value is a list or object, check `ScreenSanitizer.clean` (it only keeps scalars, and lists
   for `multiselect` and `checkboxGroup`).
5. **Use it** in a screen JSON: `{ "id": "score", "type": "rating", "bind": "feedback.score", "props": { "max": 5 } }`.
6. **Document it** in `SCREEN_SCHEMA.md` (the component table).
7. **Ship order:** frontend first, then screens that use it. Older clients hide unknown types in production.

Container components (those with `components`) must render children through `DynamicComponent` with the same `bindPrefix`
and `scope`; copy `Section` or `Tabs` in `ui/layout/index.tsx`.

## 2. A new attribute on a component

1. Add it to `ComponentDef` in `schema/types.ts` (and to `ValidationRule`, `ActionDef` or `ScreenDef` when applicable).
2. Read it in `DynamicComponent` (behaviour that applies to every component) or in the specific component.
3. If the server must honour it (anything that affects what is stored or validated), implement it in `ScreenSanitizer`,
   `ComponentState` or `ServerValidator`. Never rely on the client alone.
4. Document it in `SCREEN_SCHEMA.md`. Adding optional attributes is backward compatible.

## 3. A new validation rule type

Example: `noSpaces`.

1. Client: add a function to `validators` in `FE:.../validation/index.ts`, and the name to `ValidationRuleType` in `schema/types.ts`.
2. Server: add a `case "noSpaces"` in `ServerValidator.check`.
3. Add test cases on **both** sides (`validation.test.ts`, `ValidationTest.java`).
4. Document it in `VALIDATION_AND_RULES.md` section 2.

If you only register it on the client with `registerValidator`, the server will treat an unknown rule as valid. A server rule is mandatory.

## 4. A new rule operator

Example: `upper`.

1. Client: `jsonLogic.add_operation('upper', (v) => String(v ?? '').toUpperCase())` in `rules/ruleEngine.ts`.
2. Server: `op("upper", a -> a.length > 0 && a[0] != null ? String(a[0]).toUpperCase() : "")` in the static block of `Rules.java`.
3. Add a case to `BE:src/test/resources/rule-vectors.json`.
4. Run the vectors on both engines ([TESTING](TESTING.md) section 6). Fix any difference (null handling, number type, rounding).
5. Document it in `VALIDATION_AND_RULES.md` section 5.

An operator that exists in only one engine breaks screens: the other side cannot evaluate it.

## 5. A remote validator

See VALIDATION_AND_RULES section 8. Create a Spring `@Component("your-ref")` that implements `AsyncValidator`, then add
`{ "rule": "async", "ref": "your-ref", "message": "..." }` to the field. Write a unit test for the bean. Timeouts and failures
must not hang the request: set a short timeout on any HTTP client you use.

## 6. A new service task (integration)

Example: send a notification after the review.

1. **Delegate** `BE:src/main/java/com/sdui/platform/flow/NotifyDelegate.java`:

```java
@Component("notifyDelegate")
public class NotifyDelegate implements JavaDelegate {
  private final JourneyStore store;
  public NotifyDelegate(JourneyStore store) { this.store = store; }

  @Override
  public void execute(DelegateExecution execution) {
    String journeyId = (String) execution.getVariable("journeyId");
    JsonNode data = store.dataOf(journeyId);       // read journey data here, not from process variables
    // call the integration; write results with store.setValue(journeyId, "notify.sentAt", ...)
    execution.setVariable("notified", 1);          // small routing variable only
  }
}
```

2. **BPMN**: add `<serviceTask id="notify" flowable:delegateExpression="${notifyDelegate}"/>` and connect it with sequence flows.
3. **Failure handling:** an exception rolls back the **whole submit** (the user stays on the screen and gets a generic error). For a slow
   or unreliable system set `flowable:async="true"` on the task: the user then sees `PROCESSING` while the job runs, and Flowable retries failed jobs.
4. **Back navigation** does not undo service tasks. Make delegates idempotent (safe to run twice).
5. Test with a flow test that walks through the task.

## 7. A new action (for example "resend OTP")

1. Screen: `{ "id": "resend", "type": "CALL_API", "label": "Resend OTP" }`, or set it as the `resendAction` of an `otp` component.
2. Client: `CALL_API` posts to `/journeys/{id}/steps/{taskId}/actions/{actionId}` (already implemented in `JourneyContainer`).
3. Server: in `JourneyService.action(...)` switch on `actionId` and run your logic. Only call it after the existing checks
   (token, active task, action declared on the screen). Return `render(e, null, null)` to refresh the screen.
4. Add a rate limit: this endpoint can trigger SMS or email.

## 8. A new API endpoint

1. DTO records in `api/Dto.java` (and `schema/types.ts` or `api/client.ts` on the client).
2. A thin method in a controller. Logic goes in a `@Service` method annotated `@Transactional` (never on controllers).
3. Journey-scoped endpoints must call `store.require(journeyId)`. Anything that changes the journey should also verify the step token.
4. Return `Cache-Control: no-store` for personal data.
5. Add controller and flow tests. Add the endpoint to `API.md`.

## 9. A new language or theme

- **Language:** add `fr.json` next to `en.json` in the host app and pass it to `I18nProvider` with the locale. Keys are the `key` values in screen JSON; a missing key falls back to the screen's `default`.
  Locale selection and backend-supplied bundles are not built yet.
- **Theme:** add a `.theme-<name> { --sdui-color-primary: ...; }` block to `tokens.css` and set `meta.theme` in the screen.

## Common checklist for every feature

- [ ] Contract changes made on both sides (`types.ts` and `Dto.java`) and documented
- [ ] Anything affecting stored or validated data is enforced on the **server**
- [ ] Tests added: frontend unit tests, backend tests, and a shared rule vector for operators and rules
- [ ] `pnpm typecheck`, `pnpm test` and `mvn test` pass
- [ ] Accessible: label, `aria-invalid`, `aria-describedby`, keyboard use, no colour-only meaning
- [ ] No hardcoded text or colours; no secrets or personal data in logs
- [ ] Docs updated (SCREEN_SCHEMA, VALIDATION_AND_RULES, API, FEATURES as needed)
- [ ] Backward compatible, or a migration plan for journeys in progress
