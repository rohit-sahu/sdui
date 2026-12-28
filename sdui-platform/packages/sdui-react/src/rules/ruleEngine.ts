// The SAME custom operators must exist in the Java (backend) engine.
import jsonLogic from 'json-logic-js';
import type { Expr } from '../schema/types';
import { isEmpty, resolveDate } from '../utils';

jsonLogic.add_operation('ageFrom', (dob: string) => {
  if (!dob) return 0;
  const d = new Date(dob); const n = new Date();
  let age = n.getFullYear() - d.getFullYear();
  const m = n.getMonth() - d.getMonth();
  if (m < 0 || (m === 0 && n.getDate() < d.getDate())) age--;
  return age;
});
jsonLogic.add_operation('today', () => resolveDate('today'));
jsonLogic.add_operation('date', (v: string) => resolveDate(v));
jsonLogic.add_operation('regex', (v: unknown, p: string) => new RegExp(p).test(String(v ?? '')));
jsonLogic.add_operation('len', (v: unknown) => (Array.isArray(v) || typeof v === 'string' ? v.length : 0));
jsonLogic.add_operation('empty', (v: unknown) => isEmpty(v));
jsonLogic.add_operation('round', (v: number, d = 0) => Number(Number(v).toFixed(d)));
jsonLogic.add_operation('emi', (p: number, annualRate: number, months: number) => {
  if (!p || !months) return 0;
  const r = annualRate / 1200;
  if (!r) return Math.round(p / months);
  const f = Math.pow(1 + r, months);
  return Math.round((p * r * f) / (f - 1));
});

export const isLogic = (v: unknown): v is Record<string, unknown> => jsonLogic.is_logic(v);

export function evalRule<T>(expr: Expr | undefined | null, data: unknown, fallback: T): T {
  if (expr === undefined || expr === null) return fallback;
  if (typeof expr === 'boolean') return expr as unknown as T;
  try {
    const r = jsonLogic.apply(expr as any, data);
    return (r === undefined || r === null ? fallback : r) as T;
  } catch (e) {
    console.warn('[sdui] rule evaluation failed', expr, e);
    return fallback;
  }
}

export function resolveParams(params: Record<string, unknown> | undefined, data: unknown) {
  if (!params) return {};
  return Object.fromEntries(Object.entries(params).map(([k, v]) => [k, isLogic(v) ? evalRule(v, data, undefined) : v]));
}
