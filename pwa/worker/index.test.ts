import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import worker, { resetRateLimitForTests, type Env } from './index';

const VALID_BODY = {
  goal: 'hypertrophy',
  level: 'intermediate',
  daysPerWeek: 3,
  durationMin: 60,
  equipment: 'full_gym',
  focusNote: 'peito e costas',
};

function makePostRequest(body: unknown = VALID_BODY, token?: string): Request {
  const headers: Record<string, string> = { 'Content-Type': 'application/json' };
  if (token) headers.Authorization = `Bearer ${token}`;
  return new Request('https://abacatudo-fit.abacatudo.workers.dev/api/ai/generate-workout', {
    method: 'POST',
    headers,
    body: JSON.stringify(body),
  });
}

describe('Cloudflare Worker /api/ai/generate-workout', () => {
  beforeEach(() => {
    resetRateLimitForTests();
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  it('delega rotas não-/api/* para env.ASSETS.fetch', async () => {
    const assetsFetch = vi.fn().mockResolvedValue(new Response('<html>ok</html>', { status: 200 }));
    const env: Env = { ASSETS: { fetch: assetsFetch } };
    const req = new Request('https://abacatudo-fit.abacatudo.workers.dev/');
    const res = await worker.fetch(req, env);
    expect(res.status).toBe(200);
    expect(assetsFetch).toHaveBeenCalledTimes(1);
    expect(await res.text()).toBe('<html>ok</html>');
  });

  it('responde OPTIONS com 204 e headers CORS', async () => {
    const req = new Request('https://abacatudo-fit.abacatudo.workers.dev/api/ai/generate-workout', {
      method: 'OPTIONS',
    });
    const res = await worker.fetch(req, {});
    expect(res.status).toBe(204);
    expect(res.headers.get('Access-Control-Allow-Origin')).toBe('*');
    expect(res.headers.get('Access-Control-Allow-Methods')).toContain('POST');
    expect(res.headers.get('Access-Control-Allow-Headers')).toContain('Authorization');
  });

  it('rejeita POST sem Authorization Bearer com 401', async () => {
    const res = await worker.fetch(makePostRequest(), {});
    expect(res.status).toBe(401);
    expect(await res.json()).toMatchObject({ error: 'UNAUTHORIZED' });
  });

  it('retorna 503 AI_NOT_CONFIGURED quando JWT válido e GEMINI_API_KEY ausente', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockResolvedValue(new Response(JSON.stringify({ id: 'user-123' }), { status: 200 })),
    );
    const env: Env = {
      SUPABASE_URL: 'https://example.supabase.co',
      SUPABASE_PUBLISHABLE_KEY: 'pub-key',
    };
    const res = await worker.fetch(makePostRequest(VALID_BODY, 'valid-jwt'), env);
    expect(res.status).toBe(503);
    expect(await res.json()).toEqual({ error: 'AI_NOT_CONFIGURED', fallback: 'offline' });
  });

  it('aplica rate limit de 10 requisições/dia por usuário (11ª retorna 429)', async () => {
    vi.stubGlobal(
      'fetch',
      vi.fn().mockImplementation(() =>
        Promise.resolve(new Response(JSON.stringify({ id: 'user-rate' }), { status: 200 })),
      ),
    );
    const env: Env = {
      SUPABASE_URL: 'https://example.supabase.co',
      SUPABASE_PUBLISHABLE_KEY: 'pub-key',
    };
    for (let i = 0; i < 10; i++) {
      const r = await worker.fetch(makePostRequest(VALID_BODY, 'jwt-rate'), env);
      expect(r.status).toBe(503);
    }
    const eleventh = await worker.fetch(makePostRequest(VALID_BODY, 'jwt-rate'), env);
    expect(eleventh.status).toBe(429);
    expect(await eleventh.json()).toEqual({ error: 'RATE_LIMITED', fallback: 'offline' });
  });

  it('chama Gemini e sanitiza slugs alucinados mantendo apenas slugs reais do catálogo', async () => {
    const fetchMock = vi.fn().mockImplementation((url: string | URL) => {
      const href = url.toString();
      if (href.includes('/auth/v1/user')) {
        return Promise.resolve(new Response(JSON.stringify({ id: 'user-ai' }), { status: 200 }));
      }
      if (href.includes('generativelanguage.googleapis.com')) {
        return Promise.resolve(
          new Response(
            JSON.stringify({
              candidates: [
                {
                  content: {
                    parts: [
                      {
                        text: JSON.stringify({
                          splitLabel: 'PPL IA',
                          rationale: 'Foco em hipertrofia.',
                          days: [
                            {
                              name: 'Treino A',
                              description: 'Peito',
                              category: 'strength',
                              exercises: [
                                {
                                  slug: 'supino_reto_barra',
                                  targetSetsCount: 99,
                                  targetRepsLabel: '8-12',
                                  targetDurationSec: null,
                                  restSec: 500,
                                  notes: 'Controlado',
                                },
                                {
                                  slug: 'exercicio_inexistente',
                                  targetSetsCount: 3,
                                  targetRepsLabel: '10',
                                  targetDurationSec: null,
                                  restSec: 60,
                                  notes: 'Alucinado',
                                },
                              ],
                            },
                          ],
                        }),
                      },
                    ],
                  },
                },
              ],
            }),
            { status: 200 },
          ),
        );
      }
      return Promise.resolve(new Response('not found', { status: 404 }));
    });
    vi.stubGlobal('fetch', fetchMock);

    const env: Env = {
      SUPABASE_URL: 'https://example.supabase.co',
      SUPABASE_PUBLISHABLE_KEY: 'pub-key',
      GEMINI_API_KEY: 'fake-key-for-test',
    };
    const res = await worker.fetch(makePostRequest(VALID_BODY, 'valid-jwt'), env);
    expect(res.status).toBe(200);
    const json = (await res.json()) as {
      source: string;
      splitLabel: string;
      days: Array<{ exercises: Array<{ slug: string; targetSetsCount: number; restSec: number }> }>;
    };
    expect(json.source).toBe('ai');
    expect(json.splitLabel).toBe('PPL IA');
    expect(json.days).toHaveLength(1);
    expect(json.days[0].exercises).toHaveLength(1);
    expect(json.days[0].exercises[0].slug).toBe('supino_reto_barra');
    expect(json.days[0].exercises[0].targetSetsCount).toBe(10);
    expect(json.days[0].exercises[0].restSec).toBe(300);
  });
});
