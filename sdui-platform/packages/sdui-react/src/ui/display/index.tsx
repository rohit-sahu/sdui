import DOMPurify from 'dompurify';
import type { ActionDef, Expr, I18nText } from '../../schema/types';
import type { RendererProps } from '../../registry/types';
import { useRuntime } from '../../runtime/RuntimeContext';
import { evalRule, resolveParams } from '../../rules/ruleEngine';
import { AlertBox, type Severity } from '../shared/AlertBox';
import { Button } from '../shared/Button';
import { cx, formatValue, getIn } from '../../utils';

export function SafeHtml({ html, inline = false }: { html: string; inline?: boolean }) {
  const clean = DOMPurify.sanitize(html, { USE_PROFILES: { html: true } });
  return inline
    ? <span dangerouslySetInnerHTML={{ __html: clean }} />
    : <div className="sdui-richtext" dangerouslySetInnerHTML={{ __html: clean }} />;
}

const textOf = (p: RendererProps, key: string) =>
  p.t((p.def.props?.[key] as I18nText) ?? p.def.label, resolveParams(p.def.props?.params, p.ruleData));

export function Heading(p: RendererProps) {
  const level = Math.min(6, Math.max(1, Number(p.def.props?.level ?? 2)));
  const Tag = `h${level}` as 'h2';
  return <Tag className={cx('sdui-heading', p.def.style?.className)}>{p.label}</Tag>;
}

export function Paragraph(p: RendererProps) {
  return <p className={cx('sdui-paragraph', p.def.style?.variant && `sdui-text--${p.def.style.variant}`)}>{textOf(p, 'text')}</p>;
}

export function RichText(p: RendererProps) {
  return <SafeHtml html={textOf(p, 'html')} />;
}

export function AlertBlock(p: RendererProps) {
  return (
    <AlertBox severity={(p.def.props?.severity as Severity) ?? 'info'} title={p.label || undefined}>
      {p.def.props?.text ? textOf(p, 'text') : null}
    </AlertBox>
  );
}

export function Divider() { return <hr className="sdui-divider" />; }

export function ImageBlock(p: RendererProps) {
  return <img className="sdui-image" src={p.def.props?.src} alt={p.label} loading="lazy" style={{ maxWidth: p.def.props?.maxWidth }} />;
}

interface SummaryItem { label: I18nText; bind: string; format?: string; visibleWhen?: Expr }

export function SummaryBlock(p: RendererProps) {
  const rt = useRuntime();
  const items = (p.def.props?.items ?? []) as SummaryItem[];
  const edit = p.def.props?.editAction as ActionDef | undefined;
  return (
    <section className="sdui-summary">
      <div className="sdui-summary__head">
        {p.label && <h3>{p.label}</h3>}
        {edit && <Button variant="link" onClick={() => void rt.dispatch(edit)}>{p.t(edit.label ?? { key: 'common.edit', default: 'Edit' })}</Button>}
      </div>
      <dl>
        {items.filter((i) => evalRule(i.visibleWhen, p.ruleData, true)).map((i) => (
          <div key={i.bind} className="sdui-summary__row">
            <dt>{p.t(i.label)}</dt>
            <dd>{formatValue(getIn(p.ruleData, i.bind), i.format, p.locale)}</dd>
          </div>
        ))}
      </dl>
    </section>
  );
}
