import { fieldId } from './index';

const CONTROLS = 'input:not([disabled]),select:not([disabled]),textarea:not([disabled]),button:not([disabled])';

/**
 * A3: moves keyboard focus to the field an error belongs to.
 * The element with the field id may be the control itself, or a wrapper (radio group, checkbox group, repeater):
 * then the first enabled control inside is focused, or the wrapper itself when it has none.
 * Returns false when nothing carries that id, so the caller can fall back to the normal link behaviour.
 */
export function focusField(path: string, doc: Document = document): boolean {
  const el = doc.getElementById(fieldId(path));
  if (!el) return false;
  const isControl = el.matches('input,select,textarea,button');
  const inner = isControl ? null : el.querySelector<HTMLElement>(CONTROLS);
  const target: HTMLElement = inner ?? el;
  if (!isControl && !inner && !el.hasAttribute('tabindex')) el.setAttribute('tabindex', '-1');
  target.focus();
  target.scrollIntoView?.({ block: 'center' });
  return true;
}
