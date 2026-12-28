import { afterEach, describe, expect, it, vi } from 'vitest';
import { ApiError, createApiClient } from './client';

const ID = '11111111-1111-1111-1111-111111111111';

const fake = (status: number, body?: unknown) =>
  ({ status, ok: status >= 200 && status < 300, json: async () => body }) as unknown as Response;

const client = (extra: Parameters<typeof createApiClient>[0] extends infer O ? Partial<O> : never = {}) =>
  createApiClient({ baseUrl: 'http://api.test', retryDelaysMs: [1, 1], timeoutMs: 50, ...extra });

afterEach(() => vi.unstubAllGlobals());

describe('F9: timeouts and retries', () => {
  it('retries a GET after a 503 and then succeeds', async () => {
    const f = vi.fn()
      .mockResolvedValueOnce(fake(503, {}))
      .mockResolvedValueOnce(fake(200, { status: 'SCREEN', journey: { id: ID } }));
    vi.stubGlobal('fetch', f);
    const r = await client().current(ID);
    expect(r.status).toBe('SCREEN');
    expect(f).toHaveBeenCalledTimes(2);
  });

  it('retries a GET after a network error', async () => {
    const f = vi.fn()
      .mockRejectedValueOnce(new TypeError('Failed to fetch'))
      .mockResolvedValueOnce(fake(200, { status: 'SCREEN', journey: { id: ID } }));
    vi.stubGlobal('fetch', f);
    await client().current(ID);
    expect(f).toHaveBeenCalledTimes(2);
  });

  it('gives up after the configured number of retries', async () => {
    const f = vi.fn().mockResolvedValue(fake(503, {}));
    vi.stubGlobal('fetch', f);
    await expect(client().current(ID)).rejects.toMatchObject({ status: 503 });
    expect(f).toHaveBeenCalledTimes(3); // first try plus two retries
  });

  it('does not retry a 404', async () => {
    const f = vi.fn().mockResolvedValue(fake(404, {}));
    vi.stubGlobal('fetch', f);
    await expect(client().current(ID)).rejects.toBeInstanceOf(ApiError);
    expect(f).toHaveBeenCalledTimes(1);
  });

  it('never retries a POST', async () => {
    const f = vi.fn().mockResolvedValue(fake(503, {}));
    vi.stubGlobal('fetch', f);
    await expect(client().start({ productCode: 'PERSONAL_LOAN', channel: 'WEB', locale: 'en' }))
      .rejects.toMatchObject({ status: 503 });
    expect(f).toHaveBeenCalledTimes(1);
  });

  it('reports a timeout as ApiError status 0 and does not retry it', async () => {
    const hang = vi.fn((_url: string, init?: RequestInit) => new Promise<Response>((_resolve, reject) => {
      init?.signal?.addEventListener('abort', () => reject(new DOMException('aborted', 'AbortError')));
    }));
    vi.stubGlobal('fetch', hang);
    await expect(client({ timeoutMs: 20 }).current(ID)).rejects.toMatchObject({ status: 0, body: { code: 'TIMEOUT' } });
    expect(hang).toHaveBeenCalledTimes(1);
  });

  it('still returns the body of a 422 (field errors)', async () => {
    const body = { status: 'SCREEN', errors: [{ path: 'a', message: 'bad' }], journey: { id: ID } };
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(fake(422, body)));
    const r = await client().submit(ID, 't1', 'tok', { actionId: 'next', data: {} });
    expect(r.errors).toHaveLength(1);
  });
});

describe('V15: credentials and headers', () => {
  it('sends same-origin credentials by default and the capabilities header', async () => {
    const f = vi.fn().mockResolvedValue(fake(200, { status: 'SCREEN', journey: { id: ID } }));
    vi.stubGlobal('fetch', f);
    await client({ capabilities: () => ['text', 'card'] }).current(ID);
    const init = f.mock.calls[0]?.[1] as RequestInit;
    expect(init.credentials).toBe('same-origin');
    expect((init.headers as Headers).get('X-SDUI-Capabilities')).toBe('text,card');
  });
});
