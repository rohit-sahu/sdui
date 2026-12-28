import type { RendererProps } from '../../registry/types';
import { FieldWrapper } from '../shared/FieldWrapper';
import { controlA11y } from '../shared/a11y';
import { fieldId } from '../../utils';

export function TextArea(p: RendererProps) {
  const id = fieldId(p.path ?? p.def.id);
  const { rows = 4, maxLength, showCounter } = p.def.props ?? {};
  const v = String(p.value ?? '');
  return (
    <FieldWrapper id={id} field={p}>
      <textarea {...controlA11y(p, id)} className="sdui-input sdui-textarea" rows={rows} maxLength={maxLength}
        value={v} placeholder={p.placeholder} disabled={p.disabled} readOnly={p.readOnly}
        onChange={(e) => p.onChange(e.target.value || undefined)} onBlur={p.onBlur} />
      {showCounter && maxLength && <div className="sdui-counter" aria-live="polite">{v.length}/{maxLength}</div>}
    </FieldWrapper>
  );
}
