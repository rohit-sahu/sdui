// dropdown + multiselect (a searchable combobox is a later enhancement)
import type { ResolvedOption } from '../../schema/types';
import type { RendererProps } from '../../registry/types';
import { FieldWrapper } from '../shared/FieldWrapper';
import { controlA11y } from '../shared/a11y';
import { Spinner } from '../shared/Spinner';
import { fieldId } from '../../utils';

export function SelectInput(p: RendererProps) {
  const id = fieldId(p.path ?? p.def.id);
  const multiple = p.def.type === 'multiselect';
  const find = (s: string) => p.options.find((o) => String(o.value) === s)?.value;
  const renderOpts = (opts: ResolvedOption[]) => opts.map((o) =>
    <option key={String(o.value)} value={String(o.value)} disabled={o.disabled}>{o.label}</option>);
  const groups = p.options.some((o) => o.group)
    ? p.options.reduce<Record<string, ResolvedOption[]>>((acc, o) => { (acc[o.group ?? ''] ??= []).push(o); return acc; }, {})
    : null;

  return (
    <FieldWrapper id={id} field={p}>
      <div className="sdui-input-group">
        <select {...controlA11y(p, id)} className="sdui-input sdui-select" multiple={multiple}
          disabled={p.disabled || p.readOnly} aria-busy={p.optionsLoading || undefined}
          value={multiple ? ((p.value as unknown[]) ?? []).map(String) : p.value == null ? '' : String(p.value)}
          onChange={(e) => multiple
            ? p.onChange(Array.from(e.target.selectedOptions).map((o) => find(o.value)))
            : p.onChange(e.target.value === '' ? undefined : find(e.target.value))}
          onBlur={p.onBlur}>
          {!multiple && <option value="">{p.placeholder ?? p.t({ key: 'common.select', default: 'Select…' })}</option>}
          {groups
            ? Object.entries(groups).map(([g, opts]) => <optgroup key={g} label={p.t(g)}>{renderOpts(opts)}</optgroup>)
            : renderOpts(p.options)}
        </select>
        {p.optionsLoading && <Spinner size="sm" />}
      </div>
    </FieldWrapper>
  );
}
