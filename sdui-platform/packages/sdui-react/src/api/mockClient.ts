// Lets the frontend run before the backend is ready.
import type { ApiClient } from './client';
import type { JourneyResponse, ScreenDef, Values } from '../schema/types';

export function createMockApiClient(
  screens: ScreenDef[],
  datasources: Record<string, (p: Record<string, unknown>) => unknown[]> = {},
): ApiClient {
  let idx = 0;
  let data: Values = {};
  const delay = <T>(v: T) => new Promise<T>((r) => setTimeout(() => r(v), 300));
  const respond = (): JourneyResponse => idx >= screens.length
    ? { status: 'COMPLETED', journey: { id: 'mock' } }
    : { status: 'SCREEN', journey: { id: 'mock' },
        screen: { ...screens[idx], taskId: `task-${idx}`, stepToken: 'mock', data: { ...data, ...screens[idx].data } } };
  return {
    start: () => delay(respond()),
    current: () => delay(respond()),
    submit: (_i, _t, _s, body) => { data = { ...data, ...body.data }; idx++; return delay(respond()); },
    back: () => { idx = Math.max(0, idx - 1); return delay(respond()); },
    action: () => delay(respond()),
    saveDraft: async () => undefined,
    getDataSource: (ref, params) => delay(datasources[ref]?.(params) ?? []),
    validateAsync: async () => ({ valid: true }),
    upload: (_i, f) => delay({ id: crypto.randomUUID(), name: f.name, size: f.size, type: f.type }),
  };
}
