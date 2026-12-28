import type { ReactNode } from 'react';
import type { RendererProps } from '../../registry/types';
import { cx } from '../../utils';
import { Tooltip } from './Tooltip';

export function FieldMessages({ id, helpText, error }: { id: string; helpText?: string; error?: string }) {
  return (
    <>
      {helpText && <div id={`${id}-help`} className="sdui-help">{helpText}</div>}
      {error && <div id={`${id}-err`} className="sdui-error" role="alert">{error}</div>}
    </>
  );
}

export function FieldWrapper({ id, field: p, group = false, error = p.error, children }: {
  id: string; field: RendererProps; group?: boolean; error?: string; children: ReactNode;
}) {
  const pos = p.def.style?.labelPosition ?? 'top';
  const labelContent = (
    <>
      {p.label}
      {p.required && <span className="sdui-required" aria-hidden="true"> *</span>}
      {p.tooltip && <Tooltip text={p.tooltip} />}
    </>
  );
  const labelCls = cx('sdui-label', pos === 'hidden' && 'sdui-visually-hidden');
  const className = cx('sdui-field', `sdui-field--${pos}`, `sdui-size-${p.def.style?.size ?? 'md'}`,
    error && 'sdui-field--error', p.disabled && 'sdui-field--disabled', p.def.style?.className);
  const describedBy = [p.helpText && `${id}-help`, error && `${id}-err`].filter(Boolean).join(' ') || undefined;

  if (group) {
    return (
      <fieldset className={className} aria-describedby={describedBy}>
        {p.label && <legend className={labelCls}>{labelContent}</legend>}
        <div className="sdui-control">{children}</div>
        <FieldMessages id={id} helpText={p.helpText} error={error} />
      </fieldset>
    );
  }
  return (
    <div className={className}>
      {p.label && <label htmlFor={id} className={labelCls}>{labelContent}</label>}
      <div className="sdui-control">{children}</div>
      <FieldMessages id={id} helpText={p.helpText} error={error} />
    </div>
  );
}
