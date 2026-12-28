import { useEffect, useMemo, useState } from 'react';
import type { DataSourceDef, ResolvedOption, Values } from '../schema/types';
import { getIn, isEmpty } from '../utils';
import { resolveParams } from '../rules/ruleEngine';
import { useRuntime } from '../runtime/RuntimeContext';
import { useI18n } from '../i18n/I18nProvider';

const cache = new Map<string, { at: number; rows: unknown[] }>();
export const clearDataSourceCache = (ref?: string) => {
  for (const k of [...cache.keys()]) if (!ref || k.startsWith(`${ref}?`)) cache.delete(k);
};

export function useDataSource(ds: DataSourceDef | undefined, data: Values) {
  const { t } = useI18n();
  const runtime = useRuntime();
  const [rows, setRows] = useState<unknown[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string>();
  const paramsKey = ds?.type === 'api' ? JSON.stringify(resolveParams(ds.params, data)) : '';

  useEffect(() => {
    if (ds?.type !== 'api' || !ds.ref) return;
    const params = JSON.parse(paramsKey) as Record<string, unknown>;
    if (Object.values(params).some(isEmpty)) { setRows([]); return; } // dependent dropdown not ready
    const key = `${ds.ref}?${paramsKey}`;
    const hit = cache.get(key);
    if (hit && Date.now() - hit.at < (ds.cacheTtlSec ?? 300) * 1000) { setRows(hit.rows); return; }
    let cancelled = false;
    setLoading(true); setError(undefined);
    runtime.getDataSource(ds.ref, params)
      .then((r) => { cache.set(key, { at: Date.now(), rows: r }); if (!cancelled) setRows(r); })
      .catch(() => { if (!cancelled) setError('error.datasource'); })
      .finally(() => { if (!cancelled) setLoading(false); });
    return () => { cancelled = true; };
  }, [ds?.type, ds?.ref, paramsKey, runtime.dsVersion]); // eslint-disable-line react-hooks/exhaustive-deps

  const source: unknown[] = ds?.type === 'static' ? ds.options ?? []
    : ds?.type === 'data' ? (getIn(data, ds.path) ?? []) : ds ? rows : [];

  const options = useMemo<ResolvedOption[]>(() => {
    const vf = ds?.valueField ?? 'value'; const lf = ds?.labelField ?? 'label';
    return source.map((r: any) => ({
      value: r[vf], label: t(r[lf]), description: r.description ? t(r.description) : undefined,
      disabled: !!r.disabled, group: r.group,
    }));
  }, [source, ds?.valueField, ds?.labelField, t]);

  return { options, loading, error };
}
