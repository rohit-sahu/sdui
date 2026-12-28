// Helpers for rendering components in tests without React Testing Library (used with react-dom/server).
import type { RendererProps } from '../registry/types';
import type { ComponentDef } from '../schema/types';

export const tt = (x: unknown): string => {
  if (typeof x === 'string') return x;
  const o = x as { default?: string; key?: string } | undefined;
  return o?.default ?? o?.key ?? '';
};

export const OPTIONS = [
  { value: 'a', label: 'Option A' },
  { value: 'b', label: 'Option B' },
];

/** Minimal RendererProps. The cast is deliberate: tests set only what the component under test reads. */
export function rendererProps(def: ComponentDef, extra: Record<string, unknown> = {}): RendererProps {
  return {
    def, t: tt, path: def.bind, label: 'Label', locale: 'en-IN', value: undefined, error: undefined,
    required: false, disabled: false, readOnly: false, options: [], bindPrefix: '', ruleData: {},
    onChange: () => undefined, onBlur: () => undefined,
    ...extra,
  } as unknown as RendererProps;
}
