import type { ComponentDef, Values } from '../schema/types';
import { evalRule } from './ruleEngine';

export interface Scope { item: unknown; index: number }

export const buildRuleData = (values: Values, scope?: Scope): Values =>
  scope ? { ...values, $item: scope.item, $index: scope.index } : values;

export const isVisible = (d: ComponentDef, data: Values) => Boolean(evalRule(d.visibleWhen, data, !d.hidden));
export const isEnabled = (d: ComponentDef, data: Values) => Boolean(evalRule(d.enabledWhen, data, !d.disabled));
export const isReadOnly = (d: ComponentDef, data: Values) => Boolean(evalRule(d.readOnlyWhen, data, !!d.readOnly));
export const isRequired = (d: ComponentDef, data: Values) =>
  Boolean(evalRule(d.requiredWhen, data, !!d.required || !!d.validations?.some((v) => v.rule === 'required')));
