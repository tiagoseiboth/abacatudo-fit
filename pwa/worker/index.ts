import catalogSeed from '../src/data/catalogSeed.json';

export interface Env {
  ASSETS?: {
    fetch(request: Request): Promise<Response>;
  };
  SUPABASE_URL?: string;
  SUPABASE_PUBLISHABLE_KEY?: string;
  GEMINI_API_KEY?: string;
  GEMINI_MODEL?: string;
}

interface CatalogSeedEntry {
  slug: string;
  name: string;
  primaryMuscle: string;
}

interface GenerateWorkoutRequest {
  goal: string;
  level: string;
  daysPerWeek: number;
  durationMin: number;
  equipment: string;
  focusNote?: string | null;
}

interface GeneratedExerciseOut {
  slug: string;
  name: string;
  primaryMuscle: string;
  targetSetsCount: number;
  targetRepsLabel: string;
  targetDurationSec: number | null;
  restSec: number;
  notes: string;
}

interface GeneratedDayOut {
  name: string;
  description: string;
  category: string;
  exercises: GeneratedExerciseOut[];
}

const AI_ENDPOINT_PATH = '/api/ai/generate-workout';
const DAILY_RATE_LIMIT = 10;
const ALLOWED_CATEGORIES = new Set(['strength', 'cardio', 'running', 'sport', 'mobility', 'other']);

const DEFAULT_SUPABASE_URL = 'https://wjcankdbbbmjggttctsa.supabase.co';
const DEFAULT_SUPABASE_KEY = 'sb_publishable_6Uw6NUIAGDqewtsFrvIp0g_p3knL2XR';
const DEFAULT_GEMINI_MODEL = 'gemini-2.5-flash';

const CORS_HEADERS: Record<string, string> = {
  'Access-Control-Allow-Origin': '*',
  'Access-Control-Allow-Methods': 'POST, OPTIONS',
  'Access-Control-Allow-Headers': 'Content-Type, Authorization',
};

const CATALOG_LIST: CatalogSeedEntry[] = (catalogSeed as CatalogSeedEntry[]).map((entry) => ({
  slug: entry.slug,
  name: entry.name,
  primaryMuscle: entry.primaryMuscle,
}));

const CATALOG_BY_SLUG = new Map<string, CatalogSeedEntry>(
  CATALOG_LIST.map((entry) => [entry.slug, entry]),
);

const dailyUsage = new Map<string, number>();

export function resetRateLimitForTests(): void {
  dailyUsage.clear();
}

function jsonResponse(body: unknown, status: number): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      'Content-Type': 'application/json; charset=utf-8',
      ...CORS_HEADERS,
    },
  });
}

function getUtcDayKey(nowMs: number = Date.now()): string {
  return new Date(nowMs).toISOString().slice(0, 10);
}

function consumeDailyQuota(userId: string): boolean {
  const key = `${userId}:${getUtcDayKey()}`;
  const current = dailyUsage.get(key) ?? 0;
  if (current >= DAILY_RATE_LIMIT) {
    return false;
  }
  dailyUsage.set(key, current + 1);
  return true;
}

function clampInt(value: unknown, min: number, max: number, fallback: number): number {
  const num = typeof value === 'number' ? value : Number(value);
  if (!Number.isFinite(num)) return fallback;
  return Math.max(min, Math.min(max, Math.round(num)));
}

function parseRequestPayload(raw: unknown): GenerateWorkoutRequest | null {
  if (!raw || typeof raw !== 'object') return null;
  const obj = raw as Record<string, unknown>;
  const goal = typeof obj.goal === 'string' ? obj.goal.trim() : '';
  const level = typeof obj.level === 'string' ? obj.level.trim() : '';
  const equipment = typeof obj.equipment === 'string' ? obj.equipment.trim() : '';
  const daysPerWeek = Number(obj.daysPerWeek);
  const durationMin = Number(obj.durationMin);
  const focusNote =
    obj.focusNote === undefined || obj.focusNote === null
      ? null
      : typeof obj.focusNote === 'string'
        ? obj.focusNote.trim()
        : null;

  if (!goal || !level || !equipment) return null;
  if (!Number.isInteger(daysPerWeek) || daysPerWeek < 2 || daysPerWeek > 6) return null;
  if (!Number.isFinite(durationMin) || durationMin < 20 || durationMin > 120) return null;
  if (obj.focusNote !== undefined && obj.focusNote !== null && typeof obj.focusNote !== 'string') return null;
  if (focusNote && focusNote.length > 120) return null;

  return {
    goal,
    level,
    daysPerWeek,
    durationMin: Math.round(durationMin),
    equipment,
    focusNote,
  };
}

function sanitizePlanDays(rawDays: unknown): GeneratedDayOut[] {
  if (!Array.isArray(rawDays)) return [];
  const days: GeneratedDayOut[] = [];

  for (const rawDay of rawDays) {
    if (!rawDay || typeof rawDay !== 'object') continue;
    const dayObj = rawDay as Record<string, unknown>;
    const rawExercises = Array.isArray(dayObj.exercises) ? dayObj.exercises : [];
    const exercises: GeneratedExerciseOut[] = [];

    for (const rawEx of rawExercises) {
      if (!rawEx || typeof rawEx !== 'object') continue;
      const exObj = rawEx as Record<string, unknown>;
      const slug = typeof exObj.slug === 'string' ? exObj.slug.trim() : '';
      const catalogEntry = CATALOG_BY_SLUG.get(slug);
      if (!catalogEntry) continue;

      const durationRaw = exObj.targetDurationSec;
      const targetDurationSec =
        typeof durationRaw === 'number' && Number.isFinite(durationRaw) && durationRaw > 0
          ? clampInt(durationRaw, 10, 7200, 60)
          : null;

      exercises.push({
        slug: catalogEntry.slug,
        name: catalogEntry.name,
        primaryMuscle: catalogEntry.primaryMuscle,
        targetSetsCount: clampInt(exObj.targetSetsCount, 1, 10, 3),
        targetRepsLabel:
          typeof exObj.targetRepsLabel === 'string' && exObj.targetRepsLabel.trim()
            ? exObj.targetRepsLabel.trim().slice(0, 24)
            : '8-12',
        targetDurationSec,
        restSec: clampInt(exObj.restSec, 15, 300, 90),
        notes: typeof exObj.notes === 'string' ? exObj.notes.trim().slice(0, 160) : '',
      });
    }

    if (exercises.length === 0) continue;

    const categoryRaw = typeof dayObj.category === 'string' ? dayObj.category.trim().toLowerCase() : 'strength';
    days.push({
      name:
        typeof dayObj.name === 'string' && dayObj.name.trim()
          ? dayObj.name.trim().slice(0, 80)
          : `Treino ${days.length + 1}`,
      description:
        typeof dayObj.description === 'string' ? dayObj.description.trim().slice(0, 180) : '',
      category: ALLOWED_CATEGORIES.has(categoryRaw) ? categoryRaw : 'strength',
      exercises,
    });
  }

  return days;
}

async function verifySupabaseJwt(
  accessToken: string,
  supabaseUrl: string,
  publishableKey: string,
): Promise<string | null> {
  const baseUrl = supabaseUrl.replace(/\/+$/, '');
  const resp = await fetch(`${baseUrl}/auth/v1/user`, {
    method: 'GET',
    headers: {
      Authorization: `Bearer ${accessToken}`,
      apikey: publishableKey,
    },
  });
  if (!resp.ok) return null;
  const user = (await resp.json().catch(() => null)) as { id?: unknown } | null;
  return typeof user?.id === 'string' && user.id.trim() ? user.id.trim() : null;
}

async function callGemini(
  req: GenerateWorkoutRequest,
  apiKey: string,
  model: string,
): Promise<{ splitLabel: string; rationale: string; days: GeneratedDayOut[] } | null> {
  const catalogSummary = CATALOG_LIST.map((e) => `${e.slug} (${e.primaryMuscle}: ${e.name})`).join('\n');
  const prompt = [
    'Você é um treinador de força certificado criando fichas de treino em português (pt-BR).',
    'Responda EXCLUSIVAMENTE em JSON válido com o formato:',
    '{"splitLabel":"string","rationale":"string","days":[{"name":"string","description":"string","category":"strength|cardio|mobility","exercises":[{"slug":"slug_exato","targetSetsCount":3,"targetRepsLabel":"8-12","targetDurationSec":null,"restSec":90,"notes":""}]}]}',
    `Parâmetros do usuário: objetivo=${req.goal}, nível=${req.level}, diasPorSemana=${req.daysPerWeek}, duraçãoMin=${req.durationMin}, equipamento=${req.equipment}, foco=${req.focusNote ?? 'geral'}.`,
    'REGRA OBRIGATÓRIA: use SOMENTE slugs exatamente iguais à lista abaixo. Nunca invente slugs.',
    catalogSummary,
  ].join('\n\n');

  const url = `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(model)}:generateContent?key=${encodeURIComponent(apiKey)}`;
  const resp = await fetch(url, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      contents: [{ parts: [{ text: prompt }] }],
      generationConfig: {
        temperature: 0.4,
        responseMimeType: 'application/json',
      },
    }),
  });
  if (!resp.ok) return null;

  const data = (await resp.json().catch(() => null)) as {
    candidates?: Array<{ content?: { parts?: Array<{ text?: string }> } }>;
  } | null;
  const rawText = data?.candidates?.[0]?.content?.parts?.[0]?.text;
  if (!rawText || typeof rawText !== 'string') return null;

  const parsed = JSON.parse(rawText) as Record<string, unknown>;
  const days = sanitizePlanDays(parsed.days);
  if (days.length === 0) return null;

  return {
    splitLabel:
      typeof parsed.splitLabel === 'string' && parsed.splitLabel.trim()
        ? parsed.splitLabel.trim().slice(0, 80)
        : `Divisão ${req.daysPerWeek}x`,
    rationale:
      typeof parsed.rationale === 'string' && parsed.rationale.trim()
        ? parsed.rationale.trim().slice(0, 260)
        : 'Plano gerado por IA usando o catálogo Abacatudo Fit.',
    days,
  };
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    const url = new URL(request.url);

    if (!url.pathname.startsWith('/api/')) {
      if (env.ASSETS) {
        return env.ASSETS.fetch(request);
      }
      return new Response('Not Found', { status: 404 });
    }

    if (url.pathname !== AI_ENDPOINT_PATH) {
      return jsonResponse({ error: 'NOT_FOUND' }, 404);
    }

    if (request.method === 'OPTIONS') {
      return new Response(null, { status: 204, headers: CORS_HEADERS });
    }

    if (request.method !== 'POST') {
      return jsonResponse({ error: 'METHOD_NOT_ALLOWED' }, 405);
    }

    const authHeader = request.headers.get('Authorization') ?? '';
    const tokenMatch = /^Bearer\s+(.+)$/i.exec(authHeader.trim());
    const accessToken = tokenMatch?.[1]?.trim() ?? '';
    if (!accessToken) {
      return jsonResponse({ error: 'UNAUTHORIZED' }, 401);
    }

    const supabaseUrl = env.SUPABASE_URL?.trim() || DEFAULT_SUPABASE_URL;
    const supabaseKey = env.SUPABASE_PUBLISHABLE_KEY?.trim() || DEFAULT_SUPABASE_KEY;

    let userId: string | null = null;
    try {
      userId = await verifySupabaseJwt(accessToken, supabaseUrl, supabaseKey);
    } catch {
      userId = null;
    }
    if (!userId) {
      return jsonResponse({ error: 'INVALID_TOKEN' }, 401);
    }

    if (!consumeDailyQuota(userId)) {
      return jsonResponse({ error: 'RATE_LIMITED', fallback: 'offline' }, 429);
    }

    let rawBody: unknown;
    try {
      rawBody = await request.json();
    } catch {
      return jsonResponse({ error: 'INVALID_REQUEST' }, 400);
    }

    const payload = parseRequestPayload(rawBody);
    if (!payload) {
      return jsonResponse({ error: 'INVALID_REQUEST' }, 400);
    }

    const apiKey = env.GEMINI_API_KEY?.trim();
    if (!apiKey) {
      return jsonResponse({ error: 'AI_NOT_CONFIGURED', fallback: 'offline' }, 503);
    }

    try {
      const model = env.GEMINI_MODEL?.trim() || DEFAULT_GEMINI_MODEL;
      const generated = await callGemini(payload, apiKey, model);
      if (!generated) {
        return jsonResponse({ error: 'AI_UPSTREAM_ERROR', fallback: 'offline' }, 502);
      }
      return jsonResponse({ source: 'ai', ...generated }, 200);
    } catch {
      return jsonResponse({ error: 'AI_UPSTREAM_ERROR', fallback: 'offline' }, 502);
    }
  },
};
