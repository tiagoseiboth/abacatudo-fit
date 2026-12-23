import { describe, expect, it } from 'vitest';
import type {
  ExerciseRecord,
  SessionExerciseRecord,
  SessionSetRecord,
  WorkoutSessionRecord,
  WorkoutTemplateRecord,
} from './models';
import {
  computeBarbellPlates,
  computeExerciseProgressSeries,
  computeLastReference,
  computeProgressionSuggestion,
  computeWeeklyMuscleVolume,
  computeWeeklyRoutineSummary,
  detectLivePr,
  generateWarmupSets,
  rankSwapCandidates,
} from './qolCalculators';

const makeExercise = (overrides: Partial<ExerciseRecord>): ExerciseRecord => ({
  id: 'seed_a',
  slug: 'a',
  name: 'Ex A',
  primaryMuscle: 'chest',
  secondaryMuscles: [],
  equipment: 'Barra',
  trackingType: 'weight_reps',
  illustrationKey: 'bench_press_flat',
  viewPairType: 'lateral_top',
  instructionsText: 'Instrução',
  commonMistakesText: '',
  defaultRestSec: 90,
  externalVideoUrl: null,
  notes: '',
  isCustom: false,
  isFavorite: false,
  isArchived: false,
  updatedAtEpochMs: 0,
  ...overrides,
});

describe('qolCalculators', () => {
  it('calcula anilhas por lado com precisão', () => {
    const res = computeBarbellPlates(100, 20);
    expect(res.achievedWeightKg).toBe(100);
    expect(res.perSidePlatesKg).toEqual([25, 15]);
    expect(res.remainderKg).toBe(0);
  });

  it('gera séries de aquecimento progressivas arredondadas ao passo', () => {
    const warmups = generateWarmupSets(100, 2.5);
    expect(warmups).toEqual([
      { weightKg: 40, reps: 10, label: '40%' },
      { weightKg: 60, reps: 6, label: '60%' },
      { weightKg: 80, reps: 3, label: '80%' },
    ]);
  });

  it('detecta PR ao vivo e sugere progressão + última referência', () => {
    const sess: WorkoutSessionRecord[] = [
      {
        id: 's1',
        templateId: 't1',
        title: 'Treino A',
        category: 'strength',
        startedAtEpochMs: 1_000,
        finishedAtEpochMs: 5_000,
        durationSec: 3600,
        notes: '',
        linkedCheckinId: null,
        checkinLocalPhotoPath: null,
        updatedAtEpochMs: 5_000,
      },
    ];
    const exs: SessionExerciseRecord[] = [
      {
        id: 'se1',
        sessionId: 's1',
        exerciseId: 'seed_supino',
        exerciseNameSnapshot: 'Supino',
        trackingTypeSnapshot: 'weight_reps',
        muscleGroupSnapshot: 'chest',
        orderIndex: 0,
        supersetGroupId: null,
        restSec: 90,
        notes: '',
      },
    ];
    const sets: SessionSetRecord[] = [
      {
        id: 'st1',
        sessionExerciseId: 'se1',
        orderIndex: 0,
        setType: 'working',
        weightKg: 80,
        reps: 10,
        durationSec: null,
        distanceKm: null,
        effortType: null,
        effortValue: null,
        isCompleted: true,
        completedAtEpochMs: 2_000,
      },
    ];

    expect(computeLastReference(sess, exs, sets, 'seed_supino')?.setSummary).toContain('80 kg');
    const prog = computeProgressionSuggestion(sess, exs, sets, 'seed_supino', 'weight_reps', '8-10');
    expect(prog?.suggestedWeightKg).toBe(82.5);

    const pr = detectLivePr(sess, exs, sets, {
      exerciseId: 'seed_supino',
      weightKg: 85,
      reps: 10,
      setType: 'working',
    });
    expect(pr.isAnyPr).toBe(true);
    expect(pr.isWeightPr).toBe(true);

    const series = computeExerciseProgressSeries(sess, exs, sets, 'seed_supino');
    expect(series).toHaveLength(1);
    expect(series[0].maxWeightKg).toBe(80);
  });

  it('ordena sugestões de troca por músculo, favorito e equipamento alternativo', () => {
    const current = makeExercise({ id: 'cur', name: 'Supino Barra', primaryMuscle: 'chest', equipment: 'Barra' });
    const ranked = rankSwapCandidates(
      [
        current,
        makeExercise({ id: 'legs', name: 'Agacho', primaryMuscle: 'quads', equipment: 'Barra', isFavorite: true }),
        makeExercise({ id: 'sameEq', name: 'Supino Fechado', primaryMuscle: 'chest', equipment: 'Barra' }),
        makeExercise({ id: 'altFav', name: 'Supino Halteres', primaryMuscle: 'chest', equipment: 'Halteres', isFavorite: true }),
        makeExercise({ id: 'altNoFav', name: 'Peck Deck', primaryMuscle: 'chest', equipment: 'Máquina' }),
      ],
      current,
    );
    expect(ranked.map((r) => r.id)).toEqual(['altFav', 'altNoFav', 'sameEq', 'legs']);
  });

  it('calcula resumo semanal, rotação de ficha e volume muscular dos últimos 7 dias', () => {
    const templates: WorkoutTemplateRecord[] = [
      { id: 'tA', name: 'A', description: '', defaultCategory: 'strength', sortOrder: 0, updatedAtEpochMs: 1 },
      { id: 'tB', name: 'B', description: '', defaultCategory: 'strength', sortOrder: 1, updatedAtEpochMs: 2 },
    ];
    const now = new Date(2026, 11, 23, 12, 0, 0);
    const sessions: WorkoutSessionRecord[] = [
      {
        id: 's1',
        templateId: 'tA',
        title: 'A',
        category: 'strength',
        startedAtEpochMs: now.getTime() - 86_400_000,
        finishedAtEpochMs: now.getTime() - 80_000_000,
        durationSec: 3600,
        notes: '',
        linkedCheckinId: null,
        checkinLocalPhotoPath: null,
        updatedAtEpochMs: now.getTime(),
      },
    ];
    const summary = computeWeeklyRoutineSummary(templates, sessions, 3, now);
    expect(summary.workoutsThisWeek).toBe(1);
    expect(summary.suggestedNextTemplate?.id).toBe('tB');

    const vol = computeWeeklyMuscleVolume(
      sessions,
      [
        {
          id: 'se1',
          sessionId: 's1',
          exerciseId: 'seed_supino',
          exerciseNameSnapshot: 'Supino',
          trackingTypeSnapshot: 'weight_reps',
          muscleGroupSnapshot: 'chest',
          orderIndex: 0,
          supersetGroupId: null,
          restSec: 90,
          notes: '',
        },
      ],
      [
        {
          id: 'st1',
          sessionExerciseId: 'se1',
          orderIndex: 0,
          setType: 'working',
          weightKg: 80,
          reps: 10,
          durationSec: null,
          distanceKm: null,
          effortType: null,
          effortValue: null,
          isCompleted: true,
          completedAtEpochMs: now.getTime(),
        },
      ],
      now.getTime(),
    );
    expect(vol).toEqual([{ muscle: 'chest', completedWorkingSets: 1 }]);
  });
});
