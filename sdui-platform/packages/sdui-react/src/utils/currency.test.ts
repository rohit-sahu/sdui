import { describe, expect, it } from 'vitest';
import { currencyDecimals, parseCurrencyInput } from './currency';
import { formatValue } from './index';

describe('F10: parseCurrencyInput defaults behave as before (digits only)', () => {
  it('strips separators and letters', () => {
    expect(parseCurrencyInput('1,23,456')).toEqual({ text: '123456', value: 123456 });
    expect(parseCurrencyInput('12abc')).toEqual({ text: '12', value: 12 });
  });
  it('treats nothing usable as no value', () => {
    expect(parseCurrencyInput('').value).toBeUndefined();
    expect(parseCurrencyInput('abc').value).toBeUndefined();
  });
  it('drops a dot and a minus sign, as the old code did', () => {
    expect(parseCurrencyInput('12.5').value).toBe(125);
    expect(parseCurrencyInput('-12').value).toBe(12);
  });
});

describe('F10: decimals', () => {
  const two = { decimals: 2 };
  it('keeps up to the configured number of decimals', () => {
    expect(parseCurrencyInput('12.345', two)).toEqual({ text: '12.34', value: 12.34 });
  });
  it('keeps a trailing dot while the user is typing', () => {
    expect(parseCurrencyInput('12.', two)).toEqual({ text: '12.', value: 12 });
    expect(parseCurrencyInput('.5', two)).toEqual({ text: '.5', value: 0.5 });
  });
  it('allows only one dot', () => {
    expect(parseCurrencyInput('1.2.3', two).text).toBe('1.23');
  });
  it('a lone dot is not a value', () => {
    expect(parseCurrencyInput('.', two)).toEqual({ text: '.', value: undefined });
  });
  it('clamps the configured decimals', () => {
    expect(currencyDecimals(99)).toBe(6);
    expect(currencyDecimals(-3)).toBe(0);
    expect(currencyDecimals('x')).toBe(0);
    expect(currencyDecimals(undefined)).toBe(0);
  });
});

describe('F10: negative numbers', () => {
  const neg = { allowNegative: true };
  it('accepts a leading minus only', () => {
    expect(parseCurrencyInput('-12', neg).value).toBe(-12);
    expect(parseCurrencyInput('12-', neg).value).toBe(12);
  });
  it('a lone minus is shown but not stored', () => {
    expect(parseCurrencyInput('-', neg)).toEqual({ text: '-', value: undefined });
  });
  it('minus zero is stored as zero', () => {
    expect(Object.is(parseCurrencyInput('-0', neg).value, 0)).toBe(true);
  });
  it('works together with decimals', () => {
    expect(parseCurrencyInput('-1.5', { allowNegative: true, decimals: 2 }).value).toBe(-1.5);
  });
});

describe('F10: formatValue no longer rounds currency to whole numbers', () => {
  it('whole amounts show no decimals', () => {
    const s = formatValue(200000, 'currency:INR', 'en-IN');
    expect(s).toContain('2,00,000');
    expect(s).not.toContain('.');
  });
  it('fractional amounts keep up to two decimals', () => {
    expect(formatValue(1234.5, 'currency:INR', 'en-IN')).toContain('1,234.5');
  });
});
