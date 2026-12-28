/**
 * F10: parsing of what a user types into a currency field.
 * Defaults (0 decimals, no minus sign) keep digits only, as before.
 * Limit: the value is a JavaScript number. Exact decimal arithmetic (BigDecimal on the server) is not done yet.
 */
export interface CurrencyOptions { decimals?: number; allowNegative?: boolean }
export interface CurrencyParse { text: string; value: number | undefined }

const MAX_DECIMALS = 6;

/** Number of decimals from config. Anything that is not a whole number from 0 to 6 becomes the nearest valid one (0 if unusable). */
export function currencyDecimals(v: unknown): number {
  const n = Number(v);
  if (!Number.isFinite(n)) return 0;
  return Math.max(0, Math.min(MAX_DECIMALS, Math.floor(n)));
}

/** `text` is what to show while typing (for example "12." or "-"); `value` is what to store (undefined when nothing usable is typed). */
export function parseCurrencyInput(input: string, opts: CurrencyOptions = {}): CurrencyParse {
  const decimals = currencyDecimals(opts.decimals);
  let s = input.replace(/[^\d.\-]/g, '');
  const negative = opts.allowNegative === true && s.startsWith('-');
  s = s.replace(/-/g, '');
  if (decimals === 0) {
    s = s.replace(/\./g, '');
  } else {
    const dot = s.indexOf('.');
    if (dot >= 0) s = s.slice(0, dot + 1) + s.slice(dot + 1).replace(/\./g, '').slice(0, decimals);
  }
  const text = (negative ? '-' : '') + s;
  if (s === '' || s === '.') return { text, value: undefined };
  const n = Number(text);
  if (!Number.isFinite(n)) return { text, value: undefined };
  return { text, value: n === 0 ? 0 : n }; // never -0
}
