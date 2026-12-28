import type { FileMeta, I18nText, JourneyResponse, Values } from '../schema/types';

export interface StartRequest { productCode: string; channel: string; locale: string; context?: Values }
export interface SubmitBody { actionId: string; target?: string; data: Values }

export interface ApiClient {
  start(r: StartRequest): Promise<JourneyResponse>;
  current(journeyId: string): Promise<JourneyResponse>;
  submit(journeyId: string, taskId: string, stepToken: string, body: SubmitBody): Promise<JourneyResponse>;
  back(journeyId: string, taskId: string, stepToken: string): Promise<JourneyResponse>;
  action(journeyId: string, taskId: string, stepToken: string, actionId: string, payload?: Values): Promise<JourneyResponse>;
  saveDraft(journeyId: string, data: Values): Promise<void>;
  getDataSource(ref: string, params: Record<string, unknown>): Promise<unknown[]>;
  validateAsync(journeyId: string, ref: string, value: unknown, data: Values): Promise<{ valid: boolean; message?: I18nText }>;
  upload(journeyId: string, file: File, documentType?: string): Promise<FileMeta>;
}

export class ApiError extends Error {
  constructor(public status: number, public body?: unknown) { super(`HTTP ${status}`); }
}

interface ReqInit extends RequestInit { stepToken?: string; idempotencyKey?: string }

export function createApiClient(opts: {
  baseUrl: string;
  getToken?: () => Promise<string | undefined>;
  capabilities?: () => string[];
}): ApiClient {
  async function req<T>(path: string, init: ReqInit = {}): Promise<T> {
    const headers = new Headers(init.headers);
    headers.set('Accept', 'application/json');
    if (!(init.body instanceof FormData) && init.body) headers.set('Content-Type', 'application/json');
    const token = await opts.getToken?.();
    if (token) headers.set('Authorization', `Bearer ${token}`);
    if (init.stepToken) headers.set('X-Step-Token', init.stepToken);
    if (init.idempotencyKey) headers.set('Idempotency-Key', init.idempotencyKey);
    if (opts.capabilities) headers.set('X-SDUI-Capabilities', opts.capabilities().join(','));

    const res = await fetch(`${opts.baseUrl}${path}`, { ...init, headers, credentials: 'include' });
    const body = res.status === 204 ? undefined : await res.json().catch(() => undefined);
    if (res.status === 422 && body) return body as T; // field errors come back as JourneyResponse
    if (!res.ok) throw new ApiError(res.status, body);
    return body as T;
  }

  const j = (id: string) => `/api/v1/journeys/${encodeURIComponent(id)}`;
  const json = (b: unknown) => JSON.stringify(b);

  return {
    start: (r) => req('/api/v1/journeys', { method: 'POST', body: json(r) }),
    current: (id) => req(`${j(id)}/current`),
    submit: (id, taskId, stepToken, body) =>
      req(`${j(id)}/steps/${taskId}/submit`, { method: 'POST', body: json(body), stepToken, idempotencyKey: `${taskId}:${body.actionId}` }),
    back: (id, taskId, stepToken) => req(`${j(id)}/back`, { method: 'POST', body: json({ taskId }), stepToken }),
    action: (id, taskId, stepToken, actionId, payload) =>
      req(`${j(id)}/steps/${taskId}/actions/${actionId}`, { method: 'POST', body: json(payload ?? {}), stepToken }),
    saveDraft: (id, data) => req(`${j(id)}/draft`, { method: 'PUT', body: json({ data }) }),
    getDataSource: (ref, params) => {
      const qs = new URLSearchParams(Object.entries(params).map(([k, v]) => [k, String(v)]));
      return req(`/api/v1/datasources/${encodeURIComponent(ref)}?${qs}`);
    },
    validateAsync: (id, ref, value, data) => req(`${j(id)}/validate`, { method: 'POST', body: json({ ref, value, data }) }),
    upload: (id, file, documentType) => {
      const fd = new FormData();
      fd.append('file', file);
      if (documentType) fd.append('documentType', documentType);
      return req(`${j(id)}/documents`, { method: 'POST', body: fd });
    },
  };
}
