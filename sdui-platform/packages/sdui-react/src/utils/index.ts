export const cx = (...c: Array<string | false | null | undefined>) => c.filter(Boolean).join(' ');

export const toPath = (p: string) => p.replace(/\[(\d+)\]/g, '.$1').split('.').filter(Boolean);
export const joinPath = (...parts: Array<string | undefined>) => parts.filter(Boolean).join('.');

export function getIn(obj: unknown, path?: string): any {
  if (!path) return undefined;
  return toPath(path).reduce<any>((acc, k) => (acc == null ? undefined : acc[k]), obj);
}

export function setIn<T extends object>(obj: T, path: string, value: unknown): T {
  const keys = toPath(path);
  const root: any = Array.isArray(obj) ? [...obj] : { ...obj };
  let cur = root;
  let src: any = obj;
  keys.forEach((k, i) => {
    if (i === keys.length - 1) { cur[k] = value; return; }
    const next = src?.[k];
    const clone = Array.isArray(next) ? [...next]
      : next && typeof next === 'object' ? { ...next }
      : /^\d+$/.test(keys[i + 1]) ? [] : {};
    cur[k] = clone; cur = clone; src = next;
  });
  return root;
}

export function deepMerge(a: any, b: any): any {
  if (!b || typeof b !== 'object' || Array.isArray(b)) return b;
  const out = { ...(a ?? {}) };
  for (const [k, v] of Object.entries(b)) out[k] = v && typeof v === 'object' && !Array.isArray(v) ? deepMerge(out[k], v) : v;
  return out;
}

export const fieldId = (path: string) => `f-${path.replace(/[^\w-]/g, '-')}`;

/** Empty = null/undefined/''/[]; false counts as empty so required consent checkboxes work */
export const isEmpty = (v: unknown) =>
  v === undefined || v === null || v === '' || v === false || (Array.isArray(v) && v.length === 0);

/** 'today' | 'today-18y' | 'today+30d' | ISO string */
export function resolveDate(v: unknown): string {
  if (typeof v !== 'string') return String(v ?? '');
  const m = /^today(?:([+-]\d+)([dmy]))?$/.exec(v);
  if (!m) return v;
  const d = new Date();
  if (m[1]) {
    const n = Number(m[1]);
    if (m[2] === 'd') d.setDate(d.getDate() + n);
    if (m[2] === 'm') d.setMonth(d.getMonth() + n);
    if (m[2] === 'y') d.setFullYear(d.getFullYear() + n);
  }
  return d.toISOString().slice(0, 10);
}

const maskMatch = (m: string, c: string) => (m === '9' ? /\d/.test(c) : m === 'A' ? /[A-Za-z]/.test(c) : true);
export function applyMask(raw: string, mask: string): string {
  const chars = raw.replace(/[^A-Za-z0-9]/g, '');
  let out = ''; let i = 0;
  for (const m of mask) {
    if (i >= chars.length) break;
    if (m === '9' || m === 'A' || m === '*') {
      while (i < chars.length && !maskMatch(m, chars[i])) i++;
      if (i >= chars.length) break;
      out += chars[i++];
    } else out += m;
  }
  return out;
}
export const unmask = (v: string, mask: string) => applyMask(v, mask).replace(/[^A-Za-z0-9]/g, '');

export function matchesAccept(file: { name: string; type: string }, accept: string): boolean {
  return accept.split(',').map((s) => s.trim().toLowerCase()).filter(Boolean).some((a) =>
    a.startsWith('.') ? file.name.toLowerCase().endsWith(a)
      : a.endsWith('/*') ? file.type.startsWith(a.slice(0, -1))
      : file.type === a);
}

export function formatValue(v: unknown, format: string | undefined, locale = 'en-IN'): string {
  if (v === undefined || v === null || v === '') return '—';
  const [kind, arg] = (format ?? '').split(':');
  switch (kind) {
    case 'currency':
      return new Intl.NumberFormat(locale, { style: 'currency', currency: arg || 'INR', minimumFractionDigits: 0, maximumFractionDigits: 2 }).format(Number(v));
    case 'number': return new Intl.NumberFormat(locale).format(Number(v));
    case 'percent': return `${v}%`;
    case 'date': return new Intl.DateTimeFormat(locale, { dateStyle: 'medium' }).format(new Date(String(v)));
    case 'last4': return `•••• ${String(v).slice(-4)}`;
    default:
      if (Array.isArray(v)) return v.map((x) => (typeof x === 'object' ? x?.name ?? '' : String(x))).join(', ');
      if (typeof v === 'boolean') return v ? 'Yes' : 'No';
      return String(v);
  }
}

export function currencySymbol(currency: string, locale: string) {
  return new Intl.NumberFormat(locale, { style: 'currency', currency }).formatToParts(0)
    .find((p) => p.type === 'currency')?.value ?? currency;
}
