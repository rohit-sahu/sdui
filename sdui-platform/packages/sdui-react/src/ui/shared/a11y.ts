import type { RendererProps } from '../../registry/types';

export function controlA11y(p: RendererProps, id: string) {
  return {
    id,
    name: p.path,
    'aria-invalid': p.error ? true : undefined,
    'aria-required': p.required || undefined,
    'aria-describedby': [p.helpText && `${id}-help`, p.error && `${id}-err`].filter(Boolean).join(' ') || undefined,
    'aria-label': p.def.a11y?.ariaLabel ? p.t(p.def.a11y.ariaLabel) : undefined,
    autoFocus: p.def.a11y?.autoFocus,
    tabIndex: p.def.a11y?.tabIndex,
    'data-testid': p.def.testId ?? p.def.id,
    'data-sensitive': p.def.sensitive || undefined, // mask in session replay / analytics
  };
}
