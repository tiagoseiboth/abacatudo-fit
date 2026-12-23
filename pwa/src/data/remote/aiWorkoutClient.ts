import type { ExerciseRecord } from '../../domain/models';
import {
  generateOfflineWorkoutPlan,
  type GeneratedWorkoutPlan,
  type WorkoutGeneratorRequest,
} from '../../domain/offlineWorkoutGenerator';

const AI_ENDPOINT =
  typeof window !== 'undefined' && window.location?.origin?.includes('workers.dev')
    ? `${window.location.origin}/api/ai/generate-workout`
    : 'https://abacatudo-fit.abacatudo.workers.dev/api/ai/generate-workout';

export async function generateWorkoutPlanHybrid(
  request: WorkoutGeneratorRequest,
  catalog: ExerciseRecord[],
  accessToken?: string | null,
): Promise<GeneratedWorkoutPlan> {
  if (typeof navigator !== 'undefined' && navigator.onLine === false) {
    return generateOfflineWorkoutPlan(
      request,
      catalog,
      'Sem internet — ficha gerada no modo offline inteligente.',
    );
  }
  if (!accessToken) {
    return generateOfflineWorkoutPlan(request, catalog);
  }

  const controller = new AbortController();
  const timeout = setTimeout(() => controller.abort(), 12_000);
  try {
    const res = await fetch(AI_ENDPOINT, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Authorization: `Bearer ${accessToken}`,
      },
      body: JSON.stringify(request),
      signal: controller.signal,
    });

    if (res.status === 503) {
      return generateOfflineWorkoutPlan(
        request,
        catalog,
        'IA em nuvem aguardando chave Gemini — gerado no modo offline inteligente.',
      );
    }
    if (res.status === 429) {
      return generateOfflineWorkoutPlan(
        request,
        catalog,
        'Limite diário da IA atingido — gerado no modo offline inteligente.',
      );
    }
    if (!res.ok) {
      return generateOfflineWorkoutPlan(
        request,
        catalog,
        'Serviço de IA indisponível agora — gerado no modo offline inteligente.',
      );
    }

    const body = (await res.json()) as GeneratedWorkoutPlan;
    if (!Array.isArray(body?.days) || body.days.length === 0) {
      return generateOfflineWorkoutPlan(request, catalog);
    }
    return {
      ...body,
      source: body.source === 'ai' ? 'ai' : 'offline',
    };
  } catch {
    return generateOfflineWorkoutPlan(
      request,
      catalog,
      'Tempo esgotado ou falha de conexão — gerado no modo offline inteligente.',
    );
  } finally {
    clearTimeout(timeout);
  }
}
