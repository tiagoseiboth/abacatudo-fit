import { normalizeSearchText } from './calculators';
import type { ExerciseRecord, MuscleGroup, WorkoutCategory } from './models';

export type WorkoutGoalOption = 'hypertrophy' | 'strength' | 'conditioning' | 'mobility';
export type ExperienceLevel = 'beginner' | 'intermediate' | 'advanced';
export type EquipmentProfile = 'full_gym' | 'dumbbells_bench' | 'bodyweight' | 'machines_cables';

export interface WorkoutGeneratorRequest {
  goal: WorkoutGoalOption;
  level: ExperienceLevel;
  daysPerWeek: number; // 2..6
  durationMin: 30 | 45 | 60 | 75;
  equipment: EquipmentProfile;
  focusNote?: string;
}

export interface GeneratedWorkoutExercise {
  slug: string;
  name: string;
  primaryMuscle: MuscleGroup;
  targetSetsCount: number;
  targetRepsLabel: string;
  targetDurationSec: number | null;
  restSec: number;
  notes: string;
}

export interface GeneratedWorkoutDay {
  name: string;
  description: string;
  category: WorkoutCategory;
  exercises: GeneratedWorkoutExercise[];
}

export interface GeneratedWorkoutPlan {
  source: 'ai' | 'offline';
  splitLabel: string;
  rationale: string;
  notice?: string;
  days: GeneratedWorkoutDay[];
}

function matchesEquipment(ex: ExerciseRecord, profile: EquipmentProfile): boolean {
  const eq = normalizeSearchText(ex.equipment);
  if (profile === 'full_gym') return true;
  if (profile === 'bodyweight') {
    return (
      eq.includes('corpo') ||
      eq.includes('colchonete') ||
      eq.includes('livre') ||
      eq.includes('barra fixa') ||
      eq.includes('solo') ||
      eq.includes('parede') ||
      eq.includes('corda') ||
      eq.includes('nenhum')
    );
  }
  if (profile === 'dumbbells_bench') {
    return (
      eq.includes('halter') ||
      eq.includes('banco') ||
      eq.includes('corpo') ||
      eq.includes('colchonete') ||
      eq.includes('livre') ||
      eq.includes('solo')
    );
  }
  // machines_cables
  return (
    eq.includes('maquina') ||
    eq.includes('polia') ||
    eq.includes('cabo') ||
    eq.includes('smith') ||
    eq.includes('leg') ||
    eq.includes('cadeira') ||
    eq.includes('mesa') ||
    eq.includes('crossover') ||
    eq.includes('pec deck') ||
    eq.includes('corpo') ||
    eq.includes('banco')
  );
}

function setsAndRepsFor(goal: WorkoutGoalOption, level: ExperienceLevel): { sets: number; reps: string; rest: number } {
  const levelBonus = level === 'advanced' ? 1 : 0;
  switch (goal) {
    case 'strength':
      return { sets: Math.min(5, 3 + levelBonus + (level === 'intermediate' ? 1 : 0)), reps: '4-6', rest: 150 };
    case 'conditioning':
      return { sets: 3, reps: '12-15', rest: 45 };
    case 'mobility':
      return { sets: 2, reps: '40s', rest: 30 };
    case 'hypertrophy':
    default:
      return { sets: 3 + levelBonus, reps: '8-12', rest: 90 };
  }
}

interface DayBlueprint {
  name: string;
  description: string;
  category: WorkoutCategory;
  muscles: MuscleGroup[];
}

function buildBlueprints(days: number, goal: WorkoutGoalOption): { splitLabel: string; blueprints: DayBlueprint[] } {
  if (goal === 'mobility') {
    const count = Math.max(2, Math.min(6, days));
    return {
      splitLabel: 'Fluxos de Mobilidade & Alongamento',
      blueprints: Array.from({ length: count }, (_, idx) => ({
        name: `Mobilidade ${String.fromCharCode(65 + idx)} — Corpo Todo`,
        description: 'Sequência de amplitude articular, postura e recuperação ativa.',
        category: 'mobility',
        muscles: ['mobility', 'core', 'posterior_glutes', 'shoulders'],
      })),
    };
  }
  if (days <= 2) {
    return {
      splitLabel: 'Full Body 2x',
      blueprints: [
        { name: 'Full Body A', description: 'Peito, costas, quadríceps e core.', category: 'strength', muscles: ['chest', 'back', 'quads', 'shoulders', 'core'] },
        { name: 'Full Body B', description: 'Posterior, costas, ombros e braços.', category: 'strength', muscles: ['posterior_glutes', 'back', 'chest', 'biceps', 'triceps', 'calves'] },
      ],
    };
  }
  if (days === 3) {
    return {
      splitLabel: 'Push / Pull / Legs (ABC)',
      blueprints: [
        { name: 'Treino A — Empurrar (Push)', description: 'Peitoral, deltoides e tríceps.', category: 'strength', muscles: ['chest', 'chest', 'shoulders', 'shoulders', 'triceps'] },
        { name: 'Treino B — Puxar (Pull)', description: 'Costas, posterior de ombro e bíceps.', category: 'strength', muscles: ['back', 'back', 'shoulders', 'biceps', 'forearms'] },
        { name: 'Treino C — Pernas e Core', description: 'Quadríceps, posterior, panturrilha e core.', category: 'strength', muscles: ['quads', 'quads', 'posterior_glutes', 'calves', 'core'] },
      ],
    };
  }
  if (days === 4) {
    return {
      splitLabel: 'Upper / Lower (ABCD)',
      blueprints: [
        { name: 'Treino A — Superiores (Força)', description: 'Peito, costas, ombros e braços.', category: 'strength', muscles: ['chest', 'back', 'shoulders', 'biceps', 'triceps'] },
        { name: 'Treino B — Inferiores (Quadríceps)', description: 'Foco em quadríceps, glúteos e panturrilha.', category: 'strength', muscles: ['quads', 'quads', 'posterior_glutes', 'calves', 'core'] },
        { name: 'Treino C — Superiores (Volume)', description: 'Variações para hipertrofia superior.', category: 'strength', muscles: ['back', 'chest', 'shoulders', 'triceps', 'biceps'] },
        { name: 'Treino D — Inferiores (Posterior)', description: 'Foco em posterior, glúteos e core.', category: 'strength', muscles: ['posterior_glutes', 'posterior_glutes', 'quads', 'calves', 'core'] },
      ],
    };
  }
  const base: DayBlueprint[] = [
    { name: 'Treino A — Push', description: 'Peito, ombros e tríceps.', category: 'strength', muscles: ['chest', 'chest', 'shoulders', 'triceps', 'triceps'] },
    { name: 'Treino B — Pull', description: 'Costas, bíceps e antebraço.', category: 'strength', muscles: ['back', 'back', 'shoulders', 'biceps', 'forearms'] },
    { name: 'Treino C — Legs', description: 'Quadríceps, posterior e panturrilha.', category: 'strength', muscles: ['quads', 'quads', 'posterior_glutes', 'calves', 'core'] },
    { name: 'Treino D — Upper', description: 'Peito, costas e ombros equilibrados.', category: 'strength', muscles: ['chest', 'back', 'shoulders', 'biceps', 'triceps'] },
    { name: 'Treino E — Lower + Core', description: 'Posterior, glúteos, quadríceps e core.', category: 'strength', muscles: ['posterior_glutes', 'quads', 'calves', 'core', 'mobility'] },
  ];
  if (days >= 6) {
    base.push({
      name: 'Treino F — Condicionamento & Mobilidade',
      description: 'Cardio, core e mobilidade articular.',
      category: goal === 'conditioning' ? 'cardio' : 'mobility',
      muscles: ['cardio', 'core', 'mobility', 'posterior_glutes'],
    });
    return { splitLabel: 'PPL + Upper/Lower + Condicionamento', blueprints: base };
  }
  return { splitLabel: 'PPL + Upper/Lower (5x)', blueprints: base };
}

export function generateOfflineWorkoutPlan(
  request: WorkoutGeneratorRequest,
  catalog: ExerciseRecord[],
  notice = 'Gerado no modo offline inteligente usando os 121 exercícios do catálogo.',
): GeneratedWorkoutPlan {
  const safeDays = Math.max(2, Math.min(6, Math.round(request.daysPerWeek)));
  const maxExercisesPerDay =
    request.durationMin <= 30 ? 4 : request.durationMin <= 45 ? 5 : request.durationMin <= 60 ? 6 : 7;

  const { splitLabel, blueprints } = buildBlueprints(safeDays, request.goal);
  const defaults = setsAndRepsFor(request.goal, request.level);
  const focus = normalizeSearchText(request.focusNote ?? '');
  const available = catalog.filter((ex) => !ex.isArchived);

  const usedGlobal = new Set<string>();
  const pickExercise = (muscle: MuscleGroup, usedInDay: Set<string>): ExerciseRecord | null => {
    const byMuscle = available.filter((e) => e.primaryMuscle === muscle);
    const matchingEq = byMuscle.filter((e) => matchesEquipment(e, request.equipment));
    const pool = matchingEq.length > 0 ? matchingEq : byMuscle.length > 0 ? byMuscle : available;

    const scored = [...pool].sort((a, b) => {
      const aUnusedDay = usedInDay.has(a.slug) ? 0 : 1;
      const bUnusedDay = usedInDay.has(b.slug) ? 0 : 1;
      if (aUnusedDay !== bUnusedDay) return bUnusedDay - aUnusedDay;

      const aFocus = focus && (normalizeSearchText(a.name).includes(focus) || normalizeSearchText(a.primaryMuscle).includes(focus)) ? 1 : 0;
      const bFocus = focus && (normalizeSearchText(b.name).includes(focus) || normalizeSearchText(b.primaryMuscle).includes(focus)) ? 1 : 0;
      if (aFocus !== bFocus) return bFocus - aFocus;

      const aFav = a.isFavorite ? 1 : 0;
      const bFav = b.isFavorite ? 1 : 0;
      if (aFav !== bFav) return bFav - aFav;

      const aFresh = usedGlobal.has(a.slug) ? 0 : 1;
      const bFresh = usedGlobal.has(b.slug) ? 0 : 1;
      if (aFresh !== bFresh) return bFresh - aFresh;

      return a.slug.localeCompare(b.slug);
    });
    return scored[0] ?? null;
  };

  const days: GeneratedWorkoutDay[] = blueprints.map((bp) => {
    const usedInDay = new Set<string>();
    const targetMuscles = [...bp.muscles];
    if (request.goal === 'conditioning' && !targetMuscles.includes('cardio')) {
      targetMuscles.push('cardio');
    }
    const picked: GeneratedWorkoutExercise[] = [];
    for (const muscle of targetMuscles) {
      if (picked.length >= maxExercisesPerDay) break;
      const ex = pickExercise(muscle, usedInDay);
      if (!ex || usedInDay.has(ex.slug)) continue;
      usedInDay.add(ex.slug);
      usedGlobal.add(ex.slug);
      const isDuration = ex.trackingType === 'duration_only' || ex.trackingType === 'duration_distance';
      picked.push({
        slug: ex.slug,
        name: ex.name,
        primaryMuscle: ex.primaryMuscle,
        targetSetsCount: ex.primaryMuscle === 'cardio' ? 1 : defaults.sets,
        targetRepsLabel: isDuration ? (ex.primaryMuscle === 'cardio' ? '15 min' : '40s') : defaults.reps,
        targetDurationSec: isDuration ? (ex.primaryMuscle === 'cardio' ? 900 : 40) : null,
        restSec: ex.primaryMuscle === 'cardio' ? 60 : defaults.rest,
        notes: '',
      });
    }
    return {
      name: bp.name,
      description: bp.description,
      category: bp.category,
      exercises: picked,
    };
  });

  return {
    source: 'offline',
    splitLabel,
    rationale: `Divisão ${splitLabel} ajustada para ${safeDays}x/semana, ~${request.durationMin} min por sessão (${request.level}).`,
    notice,
    days,
  };
}
