import { useEffect, useState } from 'react';
import type { ComponentDef, Responsive } from '../../schema/types';
import type { RendererProps } from '../../registry/types';
import type { Scope } from '../../rules/state';
import { isVisible } from '../../rules/state';
import { DynamicComponent } from '../../renderer/DynamicComponent';
import { useForm } from '../../form/FormContext';
import { Grid } from '../shared/Grid';
import { Button } from '../shared/Button';
import { cx, fieldId } from '../../utils';
import { hasErrorIn } from '../../utils/errors';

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
  const form = useForm();
  const collapsible = !!def.props?.collapsible;
  const [open, setOpen] = useState(!def.props?.collapsed);
  const isCard = def.type === 'card' || def.style?.variant === 'card';
  const titleId = `${def.id}-title`;

  // F5: after a submit attempt, a collapsed section that contains an error opens. It is not forced open on every keystroke.
  const failing = hasErrorIn(def.components, p.bindPrefix, form.errors);
  useEffect(() => { if (form.submitAttempts > 0 && failing) setOpen(true); }, [form.submitAttempts, failing]);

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
  const form = useForm();
  const tabs = (p.def.components ?? []).filter((c) => isVisible(c, p.ruleData));
  const [active, setActive] = useState(0);
  const idx = Math.min(active, Math.max(tabs.length - 1, 0));

  // F5: after a submit attempt, switch to the first tab with an error when the current tab has none.
  // Keyed on submitAttempts only, so a user who then browses other tabs is not pulled back on every keystroke.
  useEffect(() => {
    if (form.submitAttempts === 0) return;
    const bad = tabs.map((tab) => hasErrorIn(tab.components, p.bindPrefix, form.errors));
    if (bad.some(Boolean) && !bad[idx]) setActive(bad.indexOf(true));
  }, [form.submitAttempts]); // eslint-disable-line react-hooks/exhaustive-deps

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

/** One accordion panel. F5: it opens after a submit attempt when it contains an error. */
function AccordionPanel({ panel, initiallyOpen, p }: { panel: ComponentDef; initiallyOpen: boolean; p: RendererProps }) {
  const form = useForm();
  const [open, setOpen] = useState(initiallyOpen);
  const failing = hasErrorIn(panel.components, p.bindPrefix, form.errors);
  useEffect(() => { if (form.submitAttempts > 0 && failing) setOpen(true); }, [form.submitAttempts, failing]);
  return (
    <details open={open} onToggle={(e) => setOpen((e.currentTarget as HTMLDetailsElement).open)}>
      <summary>{p.t(panel.label)}</summary>
      <Children defs={panel.components} bindPrefix={p.bindPrefix} scope={p.scope} columns={panel.props?.columns} />
    </details>
  );
}

export function Accordion(p: RendererProps) {
  return (
    <div className="sdui-accordion">
      {(p.def.components ?? []).filter((c) => isVisible(c, p.ruleData)).map((panel, i) => (
        <AccordionPanel key={panel.id} panel={panel} initiallyOpen={i === 0 && !!p.def.props?.firstOpen} p={p} />
      ))}
    </div>
  );
}

/** Repeating groups, e.g. nominees, co-applicants. Child binds are relative to each item. */
export function Repeater(p: RendererProps) {
  const { def, t } = p;
  const id = fieldId(p.path ?? def.id);   // A3: the error link for a repeater-level error points here
  const items: unknown[] = Array.isArray(p.value) ? p.value : [];
  const { minItems = 0, maxItems = Infinity, itemDefault = {}, itemTitle, addLabel, columns } = def.props ?? {};
  return (
    <fieldset id={id} tabIndex={-1} aria-describedby={p.error ? `${id}-err` : undefined}
      className={cx('sdui-repeater', p.error && 'sdui-field--error')}>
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
      {p.error && <div id={`${id}-err`} className="sdui-error" role="alert">{p.error}</div>}
    </fieldset>
  );
}
