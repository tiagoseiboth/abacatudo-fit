import { describe, expect, it } from 'vitest';
import type { ExerciseRecord, TemplateExerciseRecord, WorkoutTemplateRecord } from '../../domain/models';
import {
  exportTemplateToJson,
  exportTemplateToWhatsappText,
  importTemplateFromJson,
} from './templateTransfer';

const bench: ExerciseRecord = {
  id: 'seed_supino_reto_barra',
  slug: 'supino_reto_barra',
  name: 'Supino reto com barra',
  primaryMuscle: 'chest',
  secondaryMuscles: ['triceps'],
  equipment: 'Barra e banco reto',
  trackingType: 'weight_reps',
  illustrationKey: 'bench_press_flat',
  viewPairType: 'lateral_top',
  instructionsText: 'Desça até o peito.',
  commonMistakesText: '',
  defaultRestSec: 120,
  externalVideoUrl: null,
  notes: '',
  isCustom: false,
  isFavorite: false,
  isArchived: false,
  updatedAtEpochMs: 0,
};

describe('templateTransfer (.abafit-treino.json)', () => {
  it('faz round-trip preservando bi-set, descanso e exercícios', () => {
    const tpl: WorkoutTemplateRecord = {
      id: 'tpl_1',
      name: 'Peito Forte',
      description: 'Foco em carga',
      defaultCategory: 'strength',
      sortOrder: 0,
      updatedAtEpochMs: 100,
    };
    const items: TemplateExerciseRecord[] = [
      {
        id: 'te_1',
        templateId: 'tpl_1',
        exerciseId: bench.id,
        orderIndex: 0,
        supersetGroupId: 'A',
        targetSetsCount: 4,
        targetRepsLabel: '6-8',
        targetDurationSec: null,
        restSec: 120,
        notes: 'Pausa 1s no peito',
      },
    ];
    const map = new Map([[bench.id, bench]]);
    const json = exportTemplateToJson(tpl, items, map);
    const parsed = JSON.parse(json);
    expect(parsed.app).toBe('abacatudo_fit');
    expect(parsed.schemaVersion).toBe(1);

    const imported = importTemplateFromJson(json, [bench]);
    expect(imported.template.name).toBe('Peito Forte');
    expect(imported.missingExercisesToCreate).toHaveLength(0);
    expect(imported.items[0].exerciseId).toBe(bench.id);
    expect(imported.items[0].supersetGroupId).toBe('A');

    const wa = exportTemplateToWhatsappText(tpl, items, map);
    expect(wa).toContain('Peito Forte');
    expect(wa).toContain('[Bi-set]');
    expect(wa).toContain('4×6-8');
  });

  it('cria exercício customizado quando o slug não existe localmente', () => {
    const raw = JSON.stringify({
      schemaVersion: 1,
      app: 'abacatudo_fit',
      name: 'Ficha Amigo',
      exercises: [
        {
          slug: 'exercicio_novo_inexistente',
          name: 'Puxada Especial',
          primaryMuscle: 'back',
          equipment: 'Polia',
          trackingType: 'weight_reps',
          targetSetsCount: 3,
          targetRepsLabel: '10-12',
          restSec: 75,
        },
      ],
    });
    const imported = importTemplateFromJson(raw, [bench]);
    expect(imported.missingExercisesToCreate).toHaveLength(1);
    expect(imported.missingExercisesToCreate[0].name).toBe('Puxada Especial');
    expect(imported.missingExercisesToCreate[0].isCustom).toBe(true);
    expect(imported.items[0].exerciseId).toBe(imported.missingExercisesToCreate[0].id);
  });
});
