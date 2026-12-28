import type { ComponentDef, I18nText, ResolvedOption, Values } from '../schema/types';
import type { Scope } from '../rules/state';

export interface RendererProps {
  def: ComponentDef;
  path?: string;
  bindPrefix: string;
  scope?: Scope;
  value: any;
  onChange: (value: unknown) => void;
  onBlur: () => void;
  label: string;
  placeholder?: string;
  helpText?: string;
  tooltip?: string;
  error?: string;
  required: boolean;
  disabled: boolean;
  readOnly: boolean;
  options: ResolvedOption[];
  optionsLoading: boolean;
  ruleData: Values;
  t: (text?: I18nText, params?: Record<string, unknown>) => string;
  locale: string;
}
