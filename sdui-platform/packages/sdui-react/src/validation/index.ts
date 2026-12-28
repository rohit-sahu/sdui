import type { ComponentDef, FileMeta, I18nText, ValidationRule, Values } from '../schema/types';
import { getIn, isEmpty, joinPath, matchesAccept, resolveDate, setIn } from '../utils';
import { evalRule } from '../rules/ruleEngine';
import { buildRuleData, isEnabled, isRequired, isVisible, type Scope } from '../rules/state';

type Check = (rule: ValidationRule, value: unknown, data: Values) => boolean; // true = valid
const n = (v: unknown) => Number(v);
const files = (v: unknown) => (Array.isArray(v) ? v : v ? [v] : []) as FileMeta[];

export const validators: Record<string, Check> = {
  minLength: (r, v) => isEmpty(v) || String(v).length >= n(r.value),
  maxLength: (r, v) => isEmpty(v) || String(v).length <= n(r.value),
  min: (r, v) => isEmpty(v) || n(v) >= n(r.value),
  max: (r, v) => isEmpty(v) || n(v) <= n(r.value),
  pattern: (r, v) => isEmpty(v) || new RegExp(String(r.value)).test(String(v)),
  email: (_r, v) => isEmpty(v) || /^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/.test(String(v)),
  phone: (r, v) => isEmpty(v) || new RegExp(String(r.value ?? '^\\+?[0-9]{7,15}$')).test(String(v)),
  minDate: (r, v) => isEmpty(v) || String(v) >= resolveDate(r.value),
  maxDate: (r, v) => isEmpty(v) || String(v) <= resolveDate(r.value),
  minItems: (r, v) => (Array.isArray(v) ? v.length : 0) >= n(r.value),
  maxItems: (r, v) => (Array.isArray(v) ? v.length : 0) <= n(r.value),
  fileType: (r, v) => files(v).every((f) => matchesAccept(f, String(r.value))),
  fileSize: (r, v) => files(v).every((f) => f.size <= n(r.value) * 1024 * 1024),
  equalsField: (r, v, d) => v === getIn(d, r.field),
  custom: (r, _v, d) => Boolean(evalRule(r.expr, d, true)),
  async: () => true, // runs on blur via runtime.validateAsync
};

export const registerValidator = (name: string, fn: Check) => { validators[name] = fn; };

const DEFAULT_REQUIRED: I18nText = { key: 'validation.required', default: 'This field is required' };

export function validateField(def: ComponentDef, value: unknown, data: Values): I18nText | null {
  const rules = def.validations ?? [];
  if (isRequired(def, data) && isEmpty(value)) return rules.find((r) => r.rule === 'required')?.message ?? DEFAULT_REQUIRED;
  for (const r of rules) {
    if (r.rule === 'required' || r.rule === 'async') continue;
    if (r.when !== undefined && !evalRule(r.when, data, true)) continue;
    const check = validators[r.rule];
    if (check && !check(r, value, data)) return r.message;
  }
  return null;
}

type Visit = (def: ComponentDef, path: string, data: Values) => void;

/** Walks only VISIBLE components; repeaters expand per item */
export function walkVisible(defs: ComponentDef[] = [], values: Values, visit: Visit, prefix = '', scope?: Scope) {
  for (const def of defs) {
    const data = buildRuleData(values, scope);
    if (!isVisible(def, data)) continue;
    const path = def.bind ? joinPath(prefix, def.bind) : undefined;
    if (path) visit(def, path, data);
    if (def.type === 'repeater' && path) {
      const items = getIn(values, path);
      (Array.isArray(items) ? items : []).forEach((item, index) =>
        walkVisible(def.components, values, visit, `${path}.${index}`, { item, index }));
    } else if (def.components) {
      walkVisible(def.components, values, visit, prefix, scope);
    }
  }
}

export function validateTree(defs: ComponentDef[], values: Values): Record<string, I18nText> {
  const errors: Record<string, I18nText> = {};
  walkVisible(defs, values, (def, path, data) => {
    if (!isEnabled(def, data)) return;
    const err = validateField(def, getIn(values, path), data);
    if (err) errors[path] = err;
  });
  return errors;
}

/** Client-side whitelist: only visible, bound fields of the current screen are submitted */
export function collectSubmitData(defs: ComponentDef[], values: Values): Values {
  let out: Values = {};
  walkVisible(defs, values, (def, path) => {
    out = def.type === 'repeater'
      ? setIn(out, path, getIn(out, path) ?? [])
      : setIn(out, path, getIn(values, path));
  });
  return out;
}
