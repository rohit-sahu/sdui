import { describe, expect, it } from 'vitest';
import { evalRule } from './ruleEngine';

describe('custom operators (must match the Java engine)', () => {
  it('computes EMI', () => {
    expect(evalRule({ emi: [200000, 12.5, 36] }, {}, 0)).toBeGreaterThan(6000);
  });
  it('computes age from dob', () => {
    expect(evalRule({ ageFrom: ['2000-01-01'] }, {}, 0)).toBeGreaterThanOrEqual(25);
  });
  it('falls back when expr is missing', () => {
    expect(evalRule(undefined, {}, true)).toBe(true);
  });
});
