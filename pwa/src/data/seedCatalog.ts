import catalogSeedJson from './catalogSeed.json';
import type { ExerciseRecord } from '../domain/models';
import { db, type AbacatudoFitDb } from './db';

export const CATALOG_SEED: ExerciseRecord[] = (catalogSeedJson as Array<Partial<ExerciseRecord>>).map((item) => ({
  ...(item as ExerciseRecord),
  isFavorite: item.isFavorite ?? false,
}));

/** Seed idempotente dos 121 exercícios preservando notas, favoritos, customizados e arquivamentos do usuário. */
export async function seedCatalogIfNeeded(database: AbacatudoFitDb = db): Promise<number> {
  const existing = await database.exercises.toArray();
  const existingById = new Map(existing.map((e) => [e.id, e]));

  const toPut: ExerciseRecord[] = [];
  for (const seed of CATALOG_SEED) {
    const prev = existingById.get(seed.id);
    if (!prev) {
      toPut.push({ ...seed, isFavorite: false });
    } else if (!prev.isCustom) {
      // Atualiza metadados de catálogo sem sobrescrever notas pessoais, favoritos ou arquivamento
      const changed =
        prev.name !== seed.name ||
        prev.illustrationKey !== seed.illustrationKey ||
        prev.viewPairType !== seed.viewPairType ||
        prev.instructionsText !== seed.instructionsText ||
        prev.commonMistakesText !== seed.commonMistakesText ||
        typeof prev.isFavorite !== 'boolean';
      if (changed) {
        toPut.push({
          ...seed,
          notes: prev.notes,
          externalVideoUrl: prev.externalVideoUrl,
          isFavorite: prev.isFavorite ?? false,
          isArchived: prev.isArchived,
          updatedAtEpochMs: prev.updatedAtEpochMs,
        });
      }
    }
  }

  if (toPut.length > 0) {
    await database.exercises.bulkPut(toPut);
  }
  return toPut.length;
}
