import { createContext, useCallback, useContext, useMemo, type ReactNode } from 'react';
import type { I18nText } from '../schema/types';

type TFn = (text?: I18nText, params?: Record<string, unknown>) => string;
interface I18nApi { locale: string; t: TFn }

const interpolate = (s: string, p?: Record<string, unknown>) =>
  s.replace(/\{(\w+)\}/g, (_, k) => String(p?.[k] ?? ''));

const translate = (messages: Record<string, string>): TFn => (text, params) => {
  if (text === undefined || text === null) return '';
  if (typeof text === 'string') return interpolate(messages[text] ?? text, params);
  return interpolate(messages[text.key] ?? text.default ?? text.key, { ...text.params, ...params });
};

const Ctx = createContext<I18nApi>({ locale: 'en', t: translate({}) });

export function I18nProvider({ locale, messages, children }: { locale: string; messages: Record<string, string>; children: ReactNode }) {
  const t = useCallback<TFn>((x, p) => translate(messages)(x, p), [messages]);
  const value = useMemo(() => ({ locale, t }), [locale, t]);
  return <Ctx.Provider value={value}>{children}</Ctx.Provider>;
}
export const useI18n = () => useContext(Ctx);
