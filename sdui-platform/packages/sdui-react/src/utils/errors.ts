import type { ComponentDef } from '../schema/types';
import { joinPath } from './index';

/**
 * F5: does any component below `defs` have an error? `errors` is keyed by data path.
 * Binds are relative to `prefix` (the bindPrefix of the container). A repeater's items count as errors on `path.<index>...`.
 */
export function hasErrorIn(defs: ComponentDef[] | undefined, prefix: string, errors: Record<string, unknown>): boolean {
  const keys = Object.keys(errors);
  if (!keys.length) return false;
  const visit = (list: ComponentDef[] | undefined): boolean => (list ?? []).some((d) => {
    const path = d.bind ? joinPath(prefix, d.bind) : undefined;
    if (path && keys.some((k) => k === path || k.startsWith(`${path}.`))) return true;
    return d.type !== 'repeater' && visit(d.components);
  });
  return visit(defs);
}
