import { describe, expect, it } from 'vitest';
import { collectSubmitData, validateTree } from './index';
import type { ComponentDef } from '../schema/types';

const defs: ComponentDef[] = [
  { id: 'emp', type: 'radio', bind: 'a.emp', required: true },
  { id: 'company', type: 'text', bind: 'a.company',
    visibleWhen: { '==': [{ var: 'a.emp' }, 'SALARIED'] }, required: true },
  { id: 'nominees', type: 'repeater', bind: 'nominees',
    validations: [{ rule: 'minItems', value: 1, message: 'min1' }],
    components: [{ id: 'n', type: 'text', bind: 'name', required: true }] },
];

describe('validateTree', () => {
  it('skips hidden fields and validates repeater items', () => {
    const errs = validateTree(defs, { a: { emp: 'SELF' }, nominees: [{}] });
    expect(errs['a.company']).toBeUndefined();
    expect(errs['nominees.0.name']).toBeDefined();
  });

  it('requires a conditionally visible field', () => {
    expect(validateTree(defs, { a: { emp: 'SALARIED' }, nominees: [{ name: 'X' }] })['a.company']).toBeDefined();
  });

  it('submits only visible bound fields', () => {
    const out = collectSubmitData(defs, { a: { emp: 'SELF', company: 'stale' }, nominees: [{ name: 'X' }], hack: 1 });
    expect(out).toEqual({ a: { emp: 'SELF' }, nominees: [{ name: 'X' }] });
  });
});
