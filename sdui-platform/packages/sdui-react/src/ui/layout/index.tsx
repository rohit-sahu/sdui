import { useState } from 'react';
import type { ComponentDef, Responsive } from '../../schema/types';
import type { RendererProps } from '../../registry/types';
import type { Scope } from '../../rules/state';
import { isVisible } from '../../rules/state';
import { DynamicComponent } from '../../renderer/DynamicComponent';
import { Grid } from '../shared/Grid';
import { Button } from '../shared/Button';
import { cx } from '../../utils';

function Children({ defs, bindPrefix, scope, columns }: { defs?: ComponentDef[]; bindPrefix: string; scope?: Scope; columns?: Responsive<number> }) {
  return (
    <Grid columns={columns ?? 1}>
      {defs?.map((c) => <DynamicComponent key={c.id} def={c} bindPrefix={bindPrefix} scope={scope} />)}
    </Grid>
  );
}

/** section + card */
export function Section(p: RendererProps) {
  const { def } = p;
  const collapsible = !!def.props?.collapsible;
  const [open, setOpen] = useState(!def.props?.collapsed);
  const isCard = def.type === 'card' || def.style?.variant === 'card';
  const titleId = `${def.id}-title`;
  return (
    <section className={cx('sdui-section', isCard && 'sdui-card', def.style?.className)} aria-labelledby={p.label ? titleId : undefined}>
      {p.label && (
        <h2 id={titleId} className="sdui-section__title">
          {collapsible
            ? <button type="button" className="sdui-section__toggle" aria-expanded={open} aria-controls={`${def.id}-body`} onClick={() => setOpen((o) => !o)}>{p.label}</button>
            : p.label}
        </h2>
      )}
      {p.helpText && <p className="sdui-section__desc">{p.helpText}</p>}
      <div id={`${def.id}-body`} hidden={!open}>
        <Children defs={def.components} bindPrefix={p.bindPrefix} scope={p.scope} columns={def.props?.columns} />
      </div>
    </section>
  );
}

export function GridLayout(p: RendererProps) {
  return <Children defs={p.def.components} bindPrefix={p.bindPrefix} scope={p.scope} columns={p.def.props?.columns} />;
}

export function Tabs(p: RendererProps) {
  const tabs = (p.def.components ?? []).filter((c) => isVisible(c, p.ruleData));
  const [active, setActive] = useState(0);
  const idx = Math.min(active, Math.max(tabs.length - 1, 0));
  return (
    <div className="sdui-tabs">
      <div role="tablist" aria-label={p.label}>
        {tabs.map((tab, i) => (
          <button key={tab.id} type="button" role="tab" id={`${tab.id}-tab`} aria-selected={i === idx}
            aria-controls={`${tab.id}-panel`} tabIndex={i === idx ? 0 : -1} onClick={() => setActive(i)}
            onKeyDown={(e) => {
              if (e.key === 'ArrowRight') setActive((i + 1) % tabs.length);
              if (e.key === 'ArrowLeft') setActive((i - 1 + tabs.length) % tabs.length);
            }}>
            {p.t(tab.label)}
          </button>
        ))}
      </div>
      {tabs.map((tab, i) => (
        <div key={tab.id} role="tabpanel" id={`${tab.id}-panel`} aria-labelledby={`${tab.id}-tab`} hidden={i !== idx}>
          <Children defs={tab.components} bindPrefix={p.bindPrefix} scope={p.scope} columns={tab.props?.columns} />
        </div>
      ))}
    </div>
  );
}

export function Accordion(p: RendererProps) {
  return (
    <div className="sdui-accordion">
      {(p.def.components ?? []).filter((c) => isVisible(c, p.ruleData)).map((panel, i) => (
        <details key={panel.id} open={i === 0 && !!p.def.props?.firstOpen}>
          <summary>{p.t(panel.label)}</summary>
          <Children defs={panel.components} bindPrefix={p.bindPrefix} scope={p.scope} columns={panel.props?.columns} />
        </details>
      ))}
    </div>
  );
}

/** Repeating groups, e.g. nominees, co-applicants. Child binds are relative to each item. */
export function Repeater(p: RendererProps) {
  const { def, t } = p;
  const items: unknown[] = Array.isArray(p.value) ? p.value : [];
  const { minItems = 0, maxItems = Infinity, itemDefault = {}, itemTitle, addLabel, columns } = def.props ?? {};
  return (
    <fieldset className={cx('sdui-repeater', p.error && 'sdui-field--error')}>
      {p.label && <legend className="sdui-label">{p.label}{p.required && ' *'}</legend>}
      {items.map((item, i) => (
        <div key={i} className="sdui-repeater__item">
          <div className="sdui-repeater__head">
            <strong>{t(itemTitle ?? { key: 'repeater.item', default: 'Item {n}' }, { n: i + 1 })}</strong>
            {!p.readOnly && items.length > minItems && (
              <Button variant="link" onClick={() => p.onChange(items.filter((_, idx) => idx !== i))}>
                {t({ key: 'repeater.remove', default: 'Remove' })}
              </Button>
            )}
          </div>
          <Children defs={def.components} bindPrefix={`${p.path}.${i}`} scope={{ item, index: i }} columns={columns} />
        </div>
      ))}
      {!p.readOnly && items.length < maxItems && (
        <Button variant="secondary" disabled={p.disabled} onClick={() => p.onChange([...items, structuredClone(itemDefault)])}>
          {t(addLabel ?? { key: 'repeater.add', default: '+ Add' })}
        </Button>
      )}
      {p.error && <div className="sdui-error" role="alert">{p.error}</div>}
    </fieldset>
  );
}
