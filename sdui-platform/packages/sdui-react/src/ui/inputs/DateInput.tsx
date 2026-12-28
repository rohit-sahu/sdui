import type { RendererProps } from '../../registry/types';
import { FieldWrapper } from '../shared/FieldWrapper';
import { controlA11y } from '../shared/a11y';
import { fieldId, resolveDate } from '../../utils';

const TYPE: Record<string, string> = { date: 'date', time: 'time', datetime: 'datetime-local' };

export function DateInput(p: RendererProps) {
  const id = fieldId(p.path ?? p.def.id);
  const { minDate, maxDate } = p.def.props ?? {};
  return (
    <FieldWrapper id={id} field={p}>
      <input {...controlA11y(p, id)} className="sdui-input" type={TYPE[p.def.type] ?? 'date'}
        min={minDate ? resolveDate(minDate) : undefined} max={maxDate ? resolveDate(maxDate) : undefined}
        value={p.value ?? ''} disabled={p.disabled} readOnly={p.readOnly}
        onChange={(e) => p.onChange(e.target.value || undefined)} onBlur={p.onBlur} />
    </FieldWrapper>
  );
}
