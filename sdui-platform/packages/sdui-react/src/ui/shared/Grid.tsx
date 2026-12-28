// Responsive CSS grid driven by CSS variables.
import type { CSSProperties, ReactNode } from 'react';
import type { Breakpoint, ComponentDef, Responsive } from '../../schema/types';
import { cx } from '../../utils';

const BPS: Breakpoint[] = ['xs', 'sm', 'md', 'lg', 'xl'];

function responsiveVars<T extends number | string>(
  name: string, v: Responsive<T> | undefined, fallback: T, map: (x: T) => string = String,
) {
  const obj = (typeof v === 'object' && v !== null ? v : { xs: v ?? fallback }) as Partial<Record<Breakpoint, T>>;
  const style: Record<string, string> = {};
  let last: T = obj.xs ?? fallback;
  for (const bp of BPS) { last = obj[bp] ?? last; style[`--${name}-${bp}`] = map(last); }
  return style;
}

export function Grid({ columns = 1, children, className }: { columns?: Responsive<number>; children: ReactNode; className?: string }) {
  return <div className={cx('sdui-grid', className)} style={responsiveVars('cols', columns, 1) as CSSProperties}>{children}</div>;
}

const FULL_WIDTH = new Set(['section', 'card', 'grid', 'tabs', 'accordion', 'repeater', 'heading', 'paragraph', 'richText', 'alert', 'divider', 'summary', 'image']);

export function GridCell({ def, children }: { def: ComponentDef; children: ReactNode }) {
  const full = def.layout?.newRow || def.style?.fullWidth || (def.layout?.colSpan === undefined && FULL_WIDTH.has(def.type));
  const spanVars = full
    ? responsiveVars<string>('gc', undefined, '1 / -1')
    : responsiveVars<number | string>('gc', def.layout?.colSpan, 'auto', (x) => (typeof x === 'number' ? `span ${x}` : x));
  return (
    <div className={cx('sdui-cell', ...(def.layout?.hideOn ?? []).map((bp) => `sdui-hide-${bp}`))}
      style={{ ...spanVars, order: def.layout?.order, alignSelf: def.layout?.align } as CSSProperties}
      data-component={def.type}>
      {children}
    </div>
  );
}
