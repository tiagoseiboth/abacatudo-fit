import 'fake-indexeddb/auto';
import { describe, expect, it } from 'vitest';
import { AbacatudoFitDb } from './db';
import { seedCatalogIfNeeded } from './seedCatalog';

describe('seedCatalogIfNeeded', () => {
  it('faz seed idempotente dos 121 exercícios e preserva notas e customizados', async () => {
    const testDb = new AbacatudoFitDb(`test_seed_${Date.now()}_${Math.random()}`);
    try {
      const inserted = await seedCatalogIfNeeded(testDb);
      expect(inserted).toBe(121);
      expect(await testDb.exercises.count()).toBe(121);

      await testDb.exercises.update('seed_supino_reto_barra', { notes: 'Pegada média' });
      await testDb.exercises.put({
        id: 'custom_1',
        slug: 'meu_exercicio',
        name: 'Meu Exercício',
        primaryMuscle: 'chest',
        secondaryMuscles: [],
        equipment: 'Elástico',
        trackingType: 'weight_reps',
        illustrationKey: 'bench_press_flat',
        viewPairType: 'lateral_front',
        instructionsText: 'Execução customizada.',
        commonMistakesText: '',
        defaultRestSec: 60,
        externalVideoUrl: null,
        notes: 'Nota custom',
        isCustom: true,
        isFavorite: true,
        isArchived: false,
        updatedAtEpochMs: 123,
      });

      const updated = await seedCatalogIfNeeded(testDb);
      expect(updated).toBe(0);
      expect(await testDb.exercises.count()).toBe(122);
      expect((await testDb.exercises.get('seed_supino_reto_barra'))?.notes).toBe('Pegada média');
      expect((await testDb.exercises.get('custom_1'))?.name).toBe('Meu Exercício');
    } finally {
      await testDb.delete();
    }
  });
});
