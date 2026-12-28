import { useEffect, useMemo, useRef } from 'react';
import type { ComponentDef } from '../schema/types';
import { useForm } from '../form/FormContext';
import { useI18n } from '../i18n/I18nProvider';
import { useRuntime } from '../runtime/RuntimeContext';
import { useDataSource } from '../data/useDataSource';
import { evalRule } from '../rules/ruleEngine';
import { buildRuleData, isEnabled, isReadOnly, isRequired, isVisible, type Scope } from '../rules/state';
import { validateField } from '../validation';
import { getIn, isEmpty, joinPath, setIn } from '../utils';
import { resolveComponent } from '../registry/registry';
import { GridCell } from '../ui/shared/Grid';
import { ComponentErrorBoundary } from '../ui/shared/ComponentErrorBoundary';

interface Props { def: ComponentDef; bindPrefix?: string; scope?: Scope }

export function DynamicComponent({ def, bindPrefix = '', scope }: Props) {
  const form = useForm();
  const { t, locale } = useI18n();
  const runtime = useRuntime();
  const path = def.bind ? joinPath(bindPrefix, def.bind) : undefined;
  const ruleData = useMemo(() => buildRuleData(form.values, scope), [form.values, scope]);

  const visible = isVisible(def, ruleData);
  const disabled = !isEnabled(def, ruleData) || form.submitting;
  const readOnly = isReadOnly(def, ruleData);
  const required = isRequired(def, ruleData);
  const value = path ? getIn(form.values, path) : undefined;
  const { options, loading } = useDataSource(visible ? def.dataSource : undefined, ruleData);

  // 1. computed value
  const computed = def.computed ? evalRule<unknown>(def.computed, ruleData, undefined) : undefined;
  useEffect(() => {
    if (path && def.computed && computed !== undefined && !Object.is(computed, value)) form.setValue(path, computed);
  }, [computed]); // eslint-disable-line react-hooks/exhaustive-deps

  // 2. clear when hidden
  useEffect(() => {
    if (!visible && def.clearWhenHidden && path && value !== undefined) form.setValue(path, undefined);
  }, [visible]); // eslint-disable-line react-hooks/exhaustive-deps

  // 3. reset when a dependency changes (e.g. country → state)
  const depsKey = JSON.stringify((def.dependsOn ?? []).map((d) => getIn(ruleData, d)));
  const prevDeps = useRef(depsKey);
  useEffect(() => {
    if (prevDeps.current === depsKey) return;
    prevDeps.current = depsKey;
    if (path && value !== undefined) form.setValue(path, undefined);
  }, [depsKey]); // eslint-disable-line react-hooks/exhaustive-deps

  const validateNow = (v: unknown) => {
    if (!path) return null;
    const err = validateField(def, v, buildRuleData(setIn(form.values, path, v), scope));
    form.setFieldError(path, err);
    return err;
  };

  const onChange = (v: unknown) => {
    if (!path || readOnly) return;
    form.setValue(path, v);
    if (form.touched[path] || form.errors[path]) validateNow(v);
    def.events?.onChange?.forEach((a) => void runtime.dispatch(a, { source: def }));
  };

  const onBlur = () => {
    if (!path) return;
    form.touch(path);
    const err = validateNow(value);
    const asyncRule = def.validations?.find((r) => r.rule === 'async' && r.ref);
    if (!err && asyncRule && !isEmpty(value)) {
      runtime.validateAsync(asyncRule.ref!, value, form.values)
        .then((res) => { if (!res.valid) form.setFieldError(path, res.message ?? asyncRule.message); })
        .catch(() => undefined);
    }
    def.events?.onBlur?.forEach((a) => void runtime.dispatch(a, { source: def }));
  };

  if (!visible || def.type === 'hidden') return null;

  const Comp = resolveComponent(def.type);
  const error = path && form.errors[path] ? t(form.errors[path]) : undefined;

  return (
    <GridCell def={def}>
      <ComponentErrorBoundary componentId={def.id}>
        <Comp
          def={def} path={path} bindPrefix={bindPrefix} scope={scope}
          value={value} onChange={onChange} onBlur={onBlur}
          label={t(def.label)} placeholder={def.placeholder ? t(def.placeholder) : undefined}
          helpText={def.helpText ? t(def.helpText) : undefined} tooltip={def.tooltip ? t(def.tooltip) : undefined}
          error={error} required={required} disabled={disabled} readOnly={readOnly}
          options={options} optionsLoading={loading} ruleData={ruleData} t={t} locale={locale}
        />
      </ComponentErrorBoundary>
    </GridCell>
  );
}
