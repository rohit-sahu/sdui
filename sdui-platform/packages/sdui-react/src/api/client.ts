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

/** status 0 = the request timed out (body.code is 'TIMEOUT'). */
export class ApiError extends Error {
  constructor(public status: number, public body?: unknown) { super(`HTTP ${status}`); }
}

interface ReqInit extends RequestInit { stepToken?: string; idempotencyKey?: string }

const RETRYABLE_STATUS = new Set([502, 503, 504]);
const sleep = (ms: number) => new Promise<void>((resolve) => setTimeout(resolve, ms));

export function createApiClient(opts: {
  baseUrl: string;
  getToken?: () => Promise<string | undefined>;
  capabilities?: () => string[];
  /** F9: abort a request after this long. Default 15 s. */
  timeoutMs?: number;
  /** F9: abort an upload after this long. Default 60 s. */
  uploadTimeoutMs?: number;
  /** F9: waits before each retry of a GET, so the length is the number of retries. Default 300 ms then 900 ms. */
  retryDelaysMs?: number[];
  /** Default 'same-origin'. 'include' needs Access-Control-Allow-Credentials on the server (V15). */
  credentials?: RequestCredentials;
}): ApiClient {
  const timeoutMs = opts.timeoutMs ?? 15_000;
  const uploadTimeoutMs = opts.uploadTimeoutMs ?? 60_000;
  const retryDelays = opts.retryDelaysMs ?? [300, 900];
  const credentials = opts.credentials ?? 'same-origin';

  async function send<T>(path: string, init: ReqInit, timeout: number): Promise<T> {
    const { stepToken, idempotencyKey, ...fetchInit } = init;
    const headers = new Headers(fetchInit.headers);
    headers.set('Accept', 'application/json');
    if (!(fetchInit.body instanceof FormData) && fetchInit.body) headers.set('Content-Type', 'application/json');
    const token = await opts.getToken?.();
    if (token) headers.set('Authorization', `Bearer ${token}`);
    if (stepToken) headers.set('X-Step-Token', stepToken);
    if (idempotencyKey) headers.set('Idempotency-Key', idempotencyKey);
    if (opts.capabilities) headers.set('X-SDUI-Capabilities', opts.capabilities().join(','));

    const controller = new AbortController();
    let timedOut = false;
    const timer = setTimeout(() => { timedOut = true; controller.abort(); }, timeout);
    const outer = fetchInit.signal;
    const onOuterAbort = () => controller.abort();
    if (outer) {
      if (outer.aborted) controller.abort();
      else outer.addEventListener('abort', onOuterAbort, { once: true });
    }
    try {
      const res = await fetch(`${opts.baseUrl}${path}`, { ...fetchInit, headers, credentials, signal: controller.signal });
      const body = res.status === 204 ? undefined : await res.json().catch(() => undefined);
      if (res.status === 422 && body) return body as T; // field errors come back as JourneyResponse
      if (!res.ok) throw new ApiError(res.status, body);
      return body as T;
    } catch (e) {
      if (timedOut) throw new ApiError(0, { code: 'TIMEOUT' });
      throw e;
    } finally {
      clearTimeout(timer);
      outer?.removeEventListener('abort', onOuterAbort);
    }
  }

  /** F9: only GET is retried (it is safe to repeat). Timeouts are not retried: the user has already waited. */
  async function req<T>(path: string, init: ReqInit = {}): Promise<T> {
    const isGet = (init.method ?? 'GET').toUpperCase() === 'GET';
    const delays = isGet ? retryDelays : [];
    const timeout = init.body instanceof FormData ? uploadTimeoutMs : timeoutMs;
    for (let attempt = 0; ; attempt++) {
      try {
        return await send<T>(path, init, timeout);
      } catch (e) {
        const transient = e instanceof TypeError || (e instanceof ApiError && RETRYABLE_STATUS.has(e.status));
        if (!transient || attempt >= delays.length) throw e;
        await sleep(delays[attempt] ?? 0);
      }
    }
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
