// RadioGroup, Checkbox, CheckboxGroup, Toggle
import type { RendererProps } from '../../registry/types';
import { FieldMessages, FieldWrapper } from '../shared/FieldWrapper';
import { controlA11y } from '../shared/a11y';
import { SafeHtml } from '../display';
import { cx, fieldId } from '../../utils';

const same = (a: unknown, b: unknown) => a !== undefined && a !== null && String(a) === String(b);

export function RadioGroup(p: RendererProps) {
  const id = fieldId(p.path ?? p.def.id);
  const dir = p.def.props?.direction ?? 'column';
  return (
    <FieldWrapper id={id} field={p} group>
      {/* A3: this element carries the field id, so an error link has something to point at. Do not put aria-invalid here:
          the focus helper looks for the first invalid control. */}
      <div id={id} className={cx('sdui-choices', `sdui-choices--${dir}`, p.def.style?.variant === 'card' && 'sdui-choices--card')} role="radiogroup">
        {p.options.map((o, i) => {
          const oid = `${id}-${i}`;
          return (
            <label key={oid} htmlFor={oid} className={cx('sdui-choice', same(p.value, o.value) && 'is-selected')}>
              <input type="radio" id={oid} name={id} checked={same(p.value, o.value)}
                aria-invalid={p.error ? true : undefined}
                disabled={p.disabled || p.readOnly || o.disabled} onChange={() => p.onChange(o.value)} onBlur={p.onBlur}
                data-testid={`${p.def.testId ?? p.def.id}-${o.value}`} />
              <span className="sdui-choice__text"><span>{o.label}</span>{o.description && <small>{o.description}</small>}</span>
            </label>
          );
        })}
      </div>
    </FieldWrapper>
  );
}

export function Checkbox(p: RendererProps) {
  const id = fieldId(p.path ?? p.def.id);
  const rich = p.def.props?.richLabel;
  return (
    <div className={cx('sdui-field', p.error && 'sdui-field--error', p.def.style?.className)}>
      <label htmlFor={id} className="sdui-choice">
        <input type="checkbox" {...controlA11y(p, id)} checked={!!p.value} disabled={p.disabled || p.readOnly}
          onChange={(e) => p.onChange(e.target.checked)} onBlur={p.onBlur} />
        <span>
          {rich ? <SafeHtml html={p.t(rich)} inline /> : p.label}
          {p.required && <span className="sdui-required" aria-hidden="true"> *</span>}
        </span>
      </label>
      <FieldMessages id={id} helpText={p.helpText} error={p.error} />
    </div>
  );
}

export function CheckboxGroup(p: RendererProps) {
  const id = fieldId(p.path ?? p.def.id);
  const selected: unknown[] = Array.isArray(p.value) ? p.value : [];
  const toggle = (v: unknown) => p.onChange(selected.some((s) => same(s, v)) ? selected.filter((s) => !same(s, v)) : [...selected, v]);
  return (
    <FieldWrapper id={id} field={p} group>
      {/* A3: the wrapper carries the field id, and each checkbox is marked invalid so focusing the first error works. */}
      <div id={id} className={cx('sdui-choices', `sdui-choices--${p.def.props?.direction ?? 'column'}`)}>
        {p.options.map((o, i) => (
          <label key={i} htmlFor={`${id}-${i}`} className="sdui-choice">
            <input type="checkbox" id={`${id}-${i}`} checked={selected.some((s) => same(s, o.value))}
              aria-invalid={p.error ? true : undefined}
              disabled={p.disabled || p.readOnly || o.disabled} onChange={() => toggle(o.value)} onBlur={p.onBlur} />
            <span>{o.label}</span>
          </label>
        ))}
      </div>
    </FieldWrapper>
  );
}

export function Toggle(p: RendererProps) {
  const id = fieldId(p.path ?? p.def.id);
  return (
    <div className={cx('sdui-field', p.error && 'sdui-field--error')}>
      <div className="sdui-toggle-row">
        <span id={`${id}-lbl`} className="sdui-label">{p.label}</span>
        <button type="button" role="switch" {...controlA11y(p, id)} aria-checked={!!p.value} aria-labelledby={`${id}-lbl`}
          className={cx('sdui-switch', p.value && 'is-on')} disabled={p.disabled || p.readOnly}
          onClick={() => p.onChange(!p.value)} onBlur={p.onBlur}><span className="sdui-switch__thumb" /></button>
      </div>
      <FieldMessages id={id} helpText={p.helpText} error={p.error} />
    </div>
  );
}
