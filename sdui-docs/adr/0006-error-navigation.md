# ADR-0006: How validation errors are shown and reached

Status: Proposed (unverified in a browser). Gaps: A3, F5.

## Context
The error summary linked to `#f-<path>`, but radio groups, checkbox groups and repeaters had no element with that id.
Errors inside a collapsed section, a closed accordion panel or an inactive tab were hidden from the user.

## Decision
- Every field has an element with the id `f-<path>` (the control itself, or the wrapper of a group or repeater).
- `focusField(path)` focuses the control or the first enabled control inside the wrapper. The summary link calls it.
- After a submit attempt a collapsed section or closed accordion panel with an error opens, and tabs switch to the first tab with an error.
  This happens once per attempt, not on every keystroke.
- `aria-invalid` is set on the controls, never on the wrapper, because the "focus first error" code looks for the first invalid control.

## Consequences
- Tabs that contain errors have no visual marker yet.
- A repeater-level error (for example "add at least one") is announced and reachable from the summary, but is not focused automatically.
- Automated checks use axe-core in jsdom (labels, ids, ARIA validity). Contrast and layout need a real browser.
