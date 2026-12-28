import { describe, expect, it } from 'vitest';
import type { ComponentDef } from '../schema/types';
import '../rules/ruleEngine'; // registers the custom operators
import { validateField } from './index';

const field = (validations: ComponentDef['validations'], extra: Partial<ComponentDef> = {}): ComponentDef =>
  ({ id: 'x', type: 'text', bind: 'x', validations, ...extra }) as ComponentDef;

describe('R3: custom rules fail closed, like the server', () => {
  it('an expression that cannot be evaluated is invalid', () => {
    const def = field([{ rule: 'custom', expr: { noSuchOperator: [1] }, message: 'bad' }]);
    expect(validateField(def, 'abc', { x: 'abc' })).toBe('bad');
  });

  it('a true expression is valid', () => {
    const def = field([{ rule: 'custom', expr: { '>=': [{ var: 'x' }, 3] }, message: 'bad' }]);
    expect(validateField(def, 5, { x: 5 })).toBeNull();
  });

  it('a false expression is invalid', () => {
    const def = field([{ rule: 'custom', expr: { '>=': [{ var: 'x' }, 3] }, message: 'bad' }]);
    expect(validateField(def, 1, { x: 1 })).toBe('bad');
  });

  it('a null result is valid (same as the server)', () => {
    const def = field([{ rule: 'custom', expr: { var: 'missing' }, message: 'bad' }]);
    expect(validateField(def, 'abc', { x: 'abc' })).toBeNull();
  });
});

describe('R4: default format checks for email and phone', () => {
  it('an email component rejects a malformed address without any explicit rule', () => {
    const def = field([], { type: 'email' });
    expect(validateField(def, 'nope', { x: 'nope' })).toEqual(expect.objectContaining({ key: 'validation.email' }));
    expect(validateField(def, 'a@b.co', { x: 'a@b.co' })).toBeNull();
  });

  it('a phone component rejects letters without any explicit rule', () => {
    const def = field([], { type: 'phone' });
    expect(validateField(def, 'abc', { x: 'abc' })).toEqual(expect.objectContaining({ key: 'validation.phone' }));
    expect(validateField(def, '+919876543210', { x: '+919876543210' })).toBeNull();
  });

  it('an explicit phone or pattern rule replaces the default check', () => {
    const def = field([{ rule: 'pattern', value: '^[a-z]+$', message: 'letters' }], { type: 'phone' });
    expect(validateField(def, 'abc', { x: 'abc' })).toBeNull();
  });

  it('an empty optional field stays valid', () => {
    expect(validateField(field([], { type: 'email' }), undefined, {})).toBeNull();
  });
});
