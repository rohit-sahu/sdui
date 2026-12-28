export type JsonLogic = Record<string, unknown>;
export type Expr = JsonLogic | boolean;
export type Values = Record<string, any>;

export type I18nText = string | { key: string; default?: string; params?: Record<string, unknown> };

export type Breakpoint = 'xs' | 'sm' | 'md' | 'lg' | 'xl';
export type Responsive<T> = T | Partial<Record<Breakpoint, T>>;

export type CoreComponentType =
  | 'text' | 'email' | 'password' | 'phone' | 'number' | 'currency' | 'masked' | 'textarea' | 'otp'
  | 'dropdown' | 'multiselect' | 'radio' | 'checkbox' | 'checkboxGroup' | 'toggle' | 'slider'
  | 'date' | 'time' | 'datetime' | 'file' | 'hidden'
  | 'heading' | 'paragraph' | 'richText' | 'alert' | 'divider' | 'image' | 'summary'
  | 'section' | 'card' | 'grid' | 'tabs' | 'accordion' | 'repeater';
export type ComponentType = CoreComponentType | (string & {}); // plugins allowed

export interface OptionItem {
  value: string | number | boolean;
  label: I18nText;
  description?: I18nText;
  disabled?: boolean;
  group?: string;
}
export interface ResolvedOption {
  value: string | number | boolean;
  label: string;
  description?: string;
  disabled?: boolean;
  group?: string;
}

export interface DataSourceDef {
  type: 'static' | 'api' | 'data';
  options?: OptionItem[];
  ref?: string;
  params?: Record<string, unknown>;
  path?: string;
  valueField?: string;
  labelField?: string;
  cacheTtlSec?: number;
}

export type ValidationRuleType =
  | 'required' | 'minLength' | 'maxLength' | 'min' | 'max' | 'pattern' | 'email' | 'phone'
  | 'minDate' | 'maxDate' | 'minItems' | 'maxItems' | 'fileType' | 'fileSize'
  | 'equalsField' | 'custom' | 'async';

export interface ValidationRule {
  rule: ValidationRuleType;
  value?: unknown;
  expr?: JsonLogic;
  field?: string;
  ref?: string;
  when?: Expr;
  trigger?: 'change' | 'blur' | 'submit';
  message: I18nText;
}

export interface LayoutAttrs {
  colSpan?: Responsive<number>;
  order?: number;
  align?: 'start' | 'center' | 'end' | 'stretch';
  newRow?: boolean;
  hideOn?: Breakpoint[];
}
export interface StyleAttrs {
  variant?: string;
  size?: 'sm' | 'md' | 'lg';
  fullWidth?: boolean;
  className?: string;
  labelPosition?: 'top' | 'left' | 'hidden';
  prefix?: I18nText;
  suffix?: I18nText;
  icon?: string;
}
export interface A11yAttrs {
  ariaLabel?: I18nText;
  ariaDescription?: I18nText;
  role?: string;
  autoFocus?: boolean;
  tabIndex?: number;
}

export type ActionType =
  | 'SUBMIT' | 'BACK' | 'SAVE_DRAFT' | 'CANCEL' | 'EXIT' | 'NAVIGATE' | 'SET_VALUE' | 'CLEAR_VALUE'
  | 'VALIDATE' | 'REFRESH_DATASOURCE' | 'CALL_API' | 'OPEN_URL';

export interface ActionDef {
  id: string;
  type: ActionType;
  label?: I18nText;
  variant?: 'primary' | 'secondary' | 'tertiary' | 'danger' | 'link';
  icon?: string;
  visibleWhen?: Expr;
  enabledWhen?: Expr;
  validate?: boolean;
  confirm?: { title: I18nText; message: I18nText; ok?: I18nText; cancel?: I18nText };
  target?: string;
  value?: unknown;
  payload?: Record<string, unknown>;
  url?: string;
}

export interface EventHandlers {
  onChange?: ActionDef[];
  onBlur?: ActionDef[];
  onFocus?: ActionDef[];
  onClick?: ActionDef[];
}

export interface ComponentDef {
  id: string;
  type: ComponentType;
  bind?: string;
  label?: I18nText;
  placeholder?: I18nText;
  helpText?: I18nText;
  tooltip?: I18nText;
  defaultValue?: unknown;
  required?: boolean;
  disabled?: boolean;
  readOnly?: boolean;
  hidden?: boolean;
  visibleWhen?: Expr;
  enabledWhen?: Expr;
  requiredWhen?: Expr;
  readOnlyWhen?: Expr;
  computed?: JsonLogic;
  clearWhenHidden?: boolean;
  validations?: ValidationRule[];
  dataSource?: DataSourceDef;
  dependsOn?: string[];
  mask?: string;
  format?: string;
  inputMode?: 'text' | 'numeric' | 'decimal' | 'tel' | 'email' | 'url' | 'search' | 'none';
  autoComplete?: string;
  sensitive?: boolean;
  props?: Record<string, any>;
  layout?: LayoutAttrs;
  style?: StyleAttrs;
  a11y?: A11yAttrs;
  events?: EventHandlers;
  components?: ComponentDef[];
  testId?: string;
  analyticsId?: string;
}

export interface ScreenDef {
  screenId: string;
  version: number;
  taskId: string;
  stepToken: string;
  title?: I18nText;
  subtitle?: I18nText;
  progress?: { current: number; total: number; label?: I18nText; steps?: I18nText[] };
  layout?: { columns?: Responsive<number> };
  sections: ComponentDef[];
  actions?: ActionDef[];
  data?: Values;
  meta?: { locale?: string; theme?: string; allowBack?: boolean; autosaveSec?: number };
}

export type JourneyStatus = 'SCREEN' | 'PROCESSING' | 'COMPLETED' | 'ERROR' | 'REDIRECT';
export interface ServerFieldError { path: string; message: I18nText }
export interface JourneyResponse {
  status: JourneyStatus;
  screen?: ScreenDef;
  errors?: ServerFieldError[];
  journey: { id: string; stage?: string };
  message?: I18nText;
  redirectUrl?: string;
  pollAfterMs?: number;
  outcome?: string;   // APPROVED | REJECTED when status is COMPLETED
}
export interface FileMeta { id?: string; name: string; size: number; type: string }
