// text, email, password, phone, number, currency, masked
import { useState, type HTMLAttributes } from 'react';
import type { RendererProps } from '../../registry/types';
import { FieldWrapper } from '../shared/FieldWrapper';
import { controlA11y } from '../shared/a11y';
import { applyMask, currencySymbol, fieldId, unmask } from '../../utils';

const HTML_TYPE: Record<string, string> = { text: 'text', email: 'email', password: 'password', phone: 'tel', number: 'number', currency: 'text', masked: 'text' };
const INPUT_MODE: Record<string, HTMLAttributes<HTMLInputElement>['inputMode']> = { phone: 'tel', number: 'decimal', currency: 'numeric', email: 'email' };

export function TextInput(p: RendererProps) {
  const { def, t } = p;
  const id = fieldId(p.path ?? def.id);
  const [reveal, setReveal] = useState(false);
  const props = def.props ?? {};
  const raw = p.value ?? '';

  const display = def.mask ? applyMask(String(raw), def.mask)
    : def.type === 'currency' && raw !== '' ? new Intl.NumberFormat(p.locale).format(Number(raw))
    : String(raw);

  const handle = (input: string) => {
    if (def.type === 'number') return p.onChange(input === '' ? undefined : Number(input));
    if (def.type === 'currency') { const d = input.replace(/\D/g, ''); return p.onChange(d === '' ? undefined : Number(d)); }
    if (def.mask) return p.onChange(unmask(input, def.mask) || undefined);
    return p.onChange(input === '' ? undefined : input);
  };

  const prefix = def.style?.prefix ? t(def.style.prefix)
    : def.type === 'currency' ? currencySymbol(props.currency ?? 'INR', p.locale) : undefined;
  const suffix = def.style?.suffix ? t(def.style.suffix) : undefined;

  return (
    <FieldWrapper id={id} field={p}>
      <div className="sdui-input-group">
        {prefix && <span className="sdui-adornment">{prefix}</span>}
        <input
          {...controlA11y(p, id)}
          className="sdui-input"
          type={def.type === 'password' && reveal ? 'text' : HTML_TYPE[def.type] ?? 'text'}
          inputMode={def.inputMode ?? INPUT_MODE[def.type]}
          value={display}
          placeholder={p.placeholder}
          disabled={p.disabled}
          readOnly={p.readOnly}
          maxLength={def.mask ? def.mask.length : props.maxLength}
          min={props.min} max={props.max} step={props.step}
          autoComplete={def.sensitive ? 'off' : def.autoComplete}
          onChange={(e) => handle(e.target.value)}
          onBlur={p.onBlur}
        />
        {suffix && <span className="sdui-adornment">{suffix}</span>}
        {def.type === 'password' && (
          <button type="button" className="sdui-adornment sdui-adornment--btn" aria-pressed={reveal} onClick={() => setReveal((r) => !r)}>
            {t(reveal ? { key: 'common.hide', default: 'Hide' } : { key: 'common.show', default: 'Show' })}
          </button>
        )}
      </div>
    </FieldWrapper>
  );
}
