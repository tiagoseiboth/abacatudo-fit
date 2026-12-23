import { describe, expect, it } from 'vitest';
import { CATALOG_SEED } from '../data/seedCatalog';
import { generateOfflineWorkoutPlan } from './offlineWorkoutGenerator';

describe('offlineWorkoutGenerator', () => {
  const validSlugs = new Set(CATALOG_SEED.map((e) => e.slug));

  it('gera divisão PPL 3x com 100% de slugs válidos dos 121 exercícios', () => {
    const plan = generateOfflineWorkoutPlan(
      {
        goal: 'hypertrophy',
        level: 'intermediate',
        daysPerWeek: 3,
        durationMin: 60,
        equipment: 'full_gym',
      },
      CATALOG_SEED,
    );
    expect(plan.source).toBe('offline');
    expect(plan.days).toHaveLength(3);
    for (const day of plan.days) {
      expect(day.exercises.length).toBeGreaterThanOrEqual(4);
      for (const ex of day.exercises) {
        expect(validSlugs.has(ex.slug)).toBe(true);
      }
    }
  });

  it('respeita limite de tempo (30min) e perfil peso corporal com slugs válidos', () => {
    const plan = generateOfflineWorkoutPlan(
      {
        goal: 'conditioning',
        level: 'beginner',
        daysPerWeek: 2,
        durationMin: 30,
        equipment: 'bodyweight',
      },
      CATALOG_SEED,
    );
    expect(plan.days).toHaveLength(2);
    for (const day of plan.days) {
      expect(day.exercises.length).toBeLessThanOrEqual(4);
      for (const ex of day.exercises) {
        expect(validSlugs.has(ex.slug)).toBe(true);
      }
    }
  });
});
