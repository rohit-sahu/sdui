// Studio preview can provide a mock runtime.
import { createContext, useContext } from 'react';
import type { ActionDef, ComponentDef, FileMeta, I18nText, Values } from '../schema/types';

export interface Runtime {
  journeyId: string;
  locale: string;
  dsVersion: number;
  dispatch(action: ActionDef, ctx?: { source?: ComponentDef }): Promise<void>;
  upload(file: File, documentType?: string): Promise<FileMeta>;
  validateAsync(ref: string, value: unknown, values: Values): Promise<{ valid: boolean; message?: I18nText }>;
  getDataSource(ref: string, params: Record<string, unknown>): Promise<unknown[]>;
}
const Ctx = createContext<Runtime | null>(null);
export const RuntimeProvider = Ctx.Provider;
export function useRuntime(): Runtime {
  const r = useContext(Ctx);
  if (!r) throw new Error('useRuntime must be used inside a RuntimeProvider');
  return r;
}
