import type { RendererProps } from '../../registry/types';
import { FieldWrapper } from '../shared/FieldWrapper';
import { controlA11y } from '../shared/a11y';
import { fieldId, formatValue } from '../../utils';

export function Slider(p: RendererProps) {
  const id = fieldId(p.path ?? p.def.id);
  const { min = 0, max = 100, step = 1 } = p.def.props ?? {};
  const fmt = p.def.format ?? p.def.props?.format;
  const v = p.value ?? min;
  return (
    <FieldWrapper id={id} field={p}>
      <div className="sdui-slider">
        <input type="range" {...controlA11y(p, id)} min={min} max={max} step={step} value={v}
          disabled={p.disabled || p.readOnly} aria-valuetext={formatValue(v, fmt, p.locale)}
          onChange={(e) => p.onChange(Number(e.target.value))} onBlur={p.onBlur} />
        <output htmlFor={id} className="sdui-slider__value">{formatValue(v, fmt, p.locale)}</output>
      </div>
      <div className="sdui-slider__range"><span>{formatValue(min, fmt, p.locale)}</span><span>{formatValue(max, fmt, p.locale)}</span></div>
    </FieldWrapper>
  );
}
