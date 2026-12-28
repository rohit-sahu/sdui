// text, email, password, phone, number, currency, masked
import { useState, type HTMLAttributes } from 'react';
import type { RendererProps } from '../../registry/types';
import { FieldWrapper } from '../shared/FieldWrapper';
import { controlA11y } from '../shared/a11y';
import { applyMask, currencySymbol, fieldId, unmask } from '../../utils';
import { currencyDecimals, parseCurrencyInput, type CurrencyOptions } from '../../utils/currency';

const HTML_TYPE: Record<string, string> = { text: 'text', email: 'email', password: 'password', phone: 'tel', number: 'number', currency: 'text', masked: 'text' };
const INPUT_MODE: Record<string, HTMLAttributes<HTMLInputElement>['inputMode']> = { phone: 'tel', number: 'decimal', currency: 'numeric', email: 'email' };

export function TextInput(p: RendererProps) {
  const { def, t } = p;
  const id = fieldId(p.path ?? def.id);
  const [reveal, setReveal] = useState(false);
  const [draft, setDraft] = useState<string>(); // F10: the text being typed in a currency field with decimals or a minus sign
  const props = def.props ?? {};
  const raw = p.value ?? '';

  // F10: props.decimals (default 0) and props.allowNegative (default false). The defaults behave as before.
  const currency: CurrencyOptions = { decimals: currencyDecimals(props.decimals), allowNegative: props.allowNegative === true };
  const typedText = def.type === 'currency' && ((currency.decimals ?? 0) > 0 || currency.allowNegative === true);

  const display = def.mask ? applyMask(String(raw), def.mask)
    : typedText && draft !== undefined ? draft
    : def.type === 'currency' && raw !== ''
      ? new Intl.NumberFormat(p.locale, typedText ? { maximumFractionDigits: currency.decimals ?? 0 } : undefined).format(Number(raw))
    : String(raw);

  const handle = (input: string) => {
    if (def.type === 'number') return p.onChange(input === '' ? undefined : Number(input));
    if (def.type === 'currency') {
      const r = parseCurrencyInput(input, currency);
      if (typedText) setDraft(r.text);
      return p.onChange(r.value);
    }
    if (def.mask) return p.onChange(unmask(input, def.mask) || undefined);
    return p.onChange(input === '' ? undefined : input);
  };

  const prefix = def.style?.prefix ? t(def.style.prefix)
    : def.type === 'currency' ? currencySymbol(props.currency ?? 'INR', p.locale) : undefined;
  const suffix = def.style?.suffix ? t(def.style.suffix) : undefined;

  // A numeric phone keyboard has no dot or minus sign, so those cases fall back to a decimal or text keyboard.
  const inputMode = def.inputMode
    ?? (def.type === 'currency' && currency.allowNegative ? 'text'
      : def.type === 'currency' && (currency.decimals ?? 0) > 0 ? 'decimal'
      : INPUT_MODE[def.type]);

  return (
    <FieldWrapper id={id} field={p}>
      <div className="sdui-input-group">
        {prefix && <span className="sdui-adornment">{prefix}</span>}
        <input
          {...controlA11y(p, id)}
          className="sdui-input"
          type={def.type === 'password' && reveal ? 'text' : HTML_TYPE[def.type] ?? 'text'}
          inputMode={inputMode}
          value={display}
          placeholder={p.placeholder}
          disabled={p.disabled}
          readOnly={p.readOnly}
          maxLength={def.mask ? def.mask.length : props.maxLength}
          min={props.min} max={props.max} step={props.step}
          autoComplete={def.sensitive ? 'off' : def.autoComplete}
          onChange={(e) => handle(e.target.value)}
          onBlur={() => { setDraft(undefined); (p.onBlur as (() => void) | undefined)?.(); }}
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
