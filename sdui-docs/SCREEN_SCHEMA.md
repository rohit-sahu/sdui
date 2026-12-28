# Screen Schema Reference

A screen is JSON. The TypeScript contract is `FE:packages/sdui-react/src/schema/types.ts`.
Screens live in `BE:src/main/resources/shared/screens/` (shared) and `products/<CODE>/screens/` (overrides).

## 1. Screen object

```json
{
  "screenId": "personal-details",
  "version": 1,
  "title": { "key": "screen.personal.title", "default": "Tell us about yourself" },
  "subtitle": "optional text",
  "progress": { "current": 1, "total": 2, "steps": ["Details", "Review"] },
  "layout": { "columns": { "xs": 1, "md": 2 } },
  "meta": { "autosaveSec": 30, "allowBack": false, "theme": "brand-b" },
  "sections": [ ],
  "actions": [ ],
  "data": { "applicant": { "address": { "country": "IN" } } }
}
```

| Field | Meaning |
|---|---|
| `screenId` | Must equal the file name without `.json` (checked by `ConfigLintTest`) |
| `version` | Informational today (no version pinning yet) |
| `title`, `subtitle` | Text (see section 2) |
| `progress` | `current` and `total` draw a bar. `steps` (a list of text) draws a stepper. `label` is optional text. |
| `layout.columns` | Number or responsive map for the top-level grid |
| `meta.autosaveSec` | Autosave every N seconds (0 or missing: off) |
| `meta.allowBack` | `false` removes Back. The server also forces false when there is no history. |
| `meta.theme` | Adds the CSS class `theme-<name>` (see `theme/tokens.css`) |
| `sections` | List of components (usually `card` or `section`) |
| `actions` | Buttons (section 5) |
| `data` | Default values. Merged under the stored journey data. |

The server adds `taskId` and `stepToken`. Do not put them in files.

## 2. Text, responsive values and expressions

- **Text** is a string or `{ "key": "...", "default": "...", "params": { } }`. The client looks up `key` in its message file, then
  uses `default`, then the key. `{name}` placeholders are replaced from `params`.
- **Responsive values** are a number or a map: `{ "xs": 1, "md": 2, "lg": 3 }`. Breakpoints start at 0, 576, 768, 1024, 1280 px.
  A missing breakpoint inherits the one below.
- **Expressions** (`visibleWhen`, `enabledWhen`, ...) are `true`, `false` or a JsonLogic object. See [VALIDATION_AND_RULES](VALIDATION_AND_RULES.md).

## 3. Common component attributes

| Attribute | Type | Meaning |
|---|---|---|
| `id` | string | **Required**, unique within the screen |
| `type` | string | **Required**, a registered component type (section 4) |
| `bind` | string | Data path such as `applicant.address.city`. Inside a repeater it is relative to the item. A component without `bind` stores nothing. |
| `label`, `placeholder`, `helpText`, `tooltip` | text | Texts shown to the user |
| `defaultValue` | any | Used when the data has no value |
| `required`, `disabled`, `readOnly`, `hidden` | boolean | Static state |
| `requiredWhen`, `enabledWhen`, `readOnlyWhen`, `visibleWhen` | expression | Dynamic state. A rule overrides the boolean. |
| `computed` | JsonLogic | Value derived from other fields. Recalculated on the server too. |
| `clearWhenHidden` | boolean | Remove the value when the component is hidden |
| `dependsOn` | string[] | Clear the value when any listed path changes |
| `validations` | rule[] | See VALIDATION_AND_RULES |
| `dataSource` | object | Options for choice components (section 6) |
| `mask` | string | `9` digit, `A` letter, `*` any, other characters are literals (for example `AAAAA9999A`) |
| `format` | string | `currency:INR`, `number`, `percent`, `date`, `last4` (used by slider and summary) |
| `inputMode`, `autoComplete` | string | HTML hints |
| `sensitive` | boolean | Turns autocomplete off and adds `data-sensitive` for replay and analytics masking |
| `layout` | object | `colSpan` (responsive), `order`, `align` (`start`, `center`, `end`, `stretch`), `newRow`, `hideOn` (list of breakpoints) |
| `style` | object | `variant`, `size` (`sm`, `md`, `lg`), `fullWidth`, `className`, `labelPosition` (`top`, `left`, `hidden`), `prefix`, `suffix`, `icon` |
| `a11y` | object | `ariaLabel`, `ariaDescription`, `role`, `autoFocus`, `tabIndex` |
| `events` | object | `onChange`, `onBlur`, `onFocus`, `onClick`: lists of actions |
| `props` | object | Component-specific settings (section 4) |
| `components` | list | Children of layout components and repeaters |
| `testId`, `analyticsId` | string | Test and analytics hooks (`data-testid` defaults to `id`) |

Not consumed by every component yet: `style.icon`, `a11y.ariaDescription`, `a11y.role`, `events.onFocus`, `events.onClick`.
Layout components (`section`, `card`, `grid`, `heading`, ...) span the full row by default.

## 4. Component types and their `props`

| Type | Component | `props` and notes |
|---|---|---|
| `text`, `email`, `password`, `phone`, `number`, `currency`, `masked` | TextInput | `maxLength`, `min`, `max`, `step`, `currency` (default INR). `number` stores a number. `currency` stores a number with a symbol prefix. `props.decimals` (default 0) allows decimals and `props.allowNegative` allows a leading minus sign (F10). The value is still a number, not an exact decimal. `masked` needs `mask`. |
| `textarea` | TextArea | `rows` (4), `maxLength`, `showCounter` |
| `otp` | OtpInput | `length` (6), `resendAction` (an action), `resendAfterSec` (30) |
| `dropdown`, `multiselect` | SelectInput | Needs `dataSource`. Options with `group` render as optgroups. |
| `radio` | RadioGroup | `direction`: `row` or `column`. `style.variant: "card"` for card style. Needs `dataSource`. |
| `checkbox` | Checkbox | `richLabel`: sanitised HTML label (for consent text with links) |
| `checkboxGroup` | CheckboxGroup | `direction`. Needs `dataSource`. Stores a list. |
| `toggle` | Toggle | Stores a boolean |
| `slider` | Slider | `min`, `max`, `step`, `format` |
| `date`, `time`, `datetime` | DateInput | `minDate`, `maxDate`: `today`, `today-18y`, `today+30d`, `today+3m`, or an ISO date |
| `file` | FileUpload | `accept` (for example `.pdf,image/*`), `multiple`, `maxSizeMb`, `maxFiles`, `documentType`, `capture` |
| `hidden` | HiddenField | Renders nothing. Use it to carry a `computed` value. |
| `heading` | Heading | `props.level` 1 to 6. Text is `label`. |
| `paragraph` | Paragraph | `props.text` (or `label`), `props.params` (JsonLogic values) |
| `richText` | RichText | `props.html` (sanitised), `props.params` |
| `alert` | AlertBlock | `props.severity` (`info`, `success`, `warning`, `error`), `props.text`, `props.params`. Title is `label`. |
| `divider` | Divider | none |
| `image` | ImageBlock | `props.src`, `props.maxWidth`. Alt text is `label`. |
| `summary` | SummaryBlock | `props.items`: `[{ label, bind, format, visibleWhen }]`, `props.editAction` (an action) |
| `section`, `card` | Section | `props.columns`, `props.collapsible`, `props.collapsed`. `card` draws a bordered box. |
| `grid` | GridLayout | `props.columns` |
| `tabs` | Tabs | Each child is a tab: `{ id, label, components, props.columns }` |
| `accordion` | Accordion | Each child is a panel (same shape). `props.firstOpen` opens the first. |
| `repeater` | Repeater | `props.minItems`, `props.maxItems`, `props.itemDefault`, `props.itemTitle` (use `{n}`), `props.addLabel`, `props.columns`. Children bind relative to each item. |

Parameter text example (`alert` with a computed value):

```json
{ "id": "emiText", "type": "alert", "label": "Estimated EMI",
  "props": { "severity": "info",
             "text": { "key": "loan.emiText", "default": "About {emi} per month" },
             "params": { "emi": { "var": "loan.emi" } } } }
```

## 5. Actions

```json
{ "id": "next", "type": "SUBMIT", "label": "Continue", "variant": "primary",
  "confirm": { "title": "Confirm details", "message": "Are the details correct?" },
  "validate": true, "visibleWhen": true, "enabledWhen": true }
```

| Type | Client behaviour | Server |
|---|---|---|
| `SUBMIT`, `NAVIGATE` | Validate (unless `validate: false`), then submit to the backend | Handled |
| `BACK` | Ask the backend to go back | Handled |
| `SAVE_DRAFT` | Save a draft and show a banner | Handled (`/draft`) |
| `CALL_API` | Post the form data to the action endpoint | Extension point, no handlers shipped |
| `VALIDATE` | Validate the screen without submitting | none |
| `SET_VALUE` (`target`, `value`), `CLEAR_VALUE` (`target`) | Change a field. `value` may be JsonLogic. | none |
| `REFRESH_DATASOURCE` (`target` = ref) | Clear the option cache and reload | none |
| `OPEN_URL` (`url`) | Open in a new tab | none |
| `CANCEL`, `EXIT` | Call the host app's `onExit` | none |

Other action attributes: `label`, `variant` (`primary`, `secondary`, `tertiary`, `danger`, `link`), `icon`, `confirm`,
`payload`. The server only accepts `SUBMIT` and `NAVIGATE` actions that exist on the current screen. `validate: false`
is read from **your configuration**, never from the client. A screen needs one `SUBMIT` action with the default
(primary) variant for the Enter key to submit it.

## 6. Data sources

| Type | Use | Example |
|---|---|---|
| `static` | Fixed options in the screen | `{ "type": "static", "options": [ { "value": "IN", "label": "India" } ] }` |
| `api` | Options from `GET /datasources/{ref}` | `{ "type": "api", "ref": "states", "params": { "country": { "var": "applicant.address.country" } } }` |
| `data` | Options from a list in the form data | `{ "type": "data", "path": "vehicles", "valueField": "id", "labelField": "name" }` |

Option shape: `{ "value", "label", "description", "disabled", "group" }`. Other keys: `valueField`, `labelField`, `cacheTtlSec`.
A param whose JsonLogic value is empty stops the request (the list stays empty). Server-side data sources are files in `datasources/<ref>.json`:

```json
{ "filterBy": "country", "options": [ { "value": "KA", "label": "Karnataka", "country": "IN" } ] }
```

The server validates a submitted value against **static** options and against **api** options (it reads the data source again with the submitted parameters, R5). Options from a **data** path are not checked yet.

## 7. Rules for authors

1. Every `id` is unique in the screen. Every `bind` is in the data model you intend to store.
2. A field not on the screen can never be saved. If you remove it from the screen, its stored value is also removed on the next submit.
3. Keep `bind` paths stable once released. Renaming one orphans stored data.
4. Use text keys with a `default`, so a missing message still shows readable text.
5. Run `mvn test` after every change. `ConfigLintTest` catches duplicate ids, unknown types and a `screenId` that does not match the file.
6. A new component `type` must be registered in the frontend before a screen uses it.
