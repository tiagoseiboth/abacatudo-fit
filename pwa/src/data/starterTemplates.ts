import type {
  TemplateExerciseRecord,
  WorkoutCategory,
  WorkoutTemplateRecord,
} from '../domain/models';

export interface StarterPresetExercise {
  slug: string;
  sets: number;
  reps: string;
  durationSec?: number;
  restSec?: number;
  supersetGroup?: string;
}

export interface StarterPreset {
  key: string;
  name: string;
  description: string;
  category: WorkoutCategory;
  items: StarterPresetExercise[];
}

export const STARTER_WORKOUT_PRESETS: StarterPreset[] = [
  {
    key: 'push_a',
    name: 'Treino A — Peito, Ombros e Tríceps',
    description: 'Base clássica de empurrar (Push) equilibrada.',
    category: 'strength',
    items: [
      { slug: 'supino_reto_barra', sets: 4, reps: '6-10', restSec: 120 },
      { slug: 'supino_inclinado_halteres', sets: 3, reps: '8-12', restSec: 90 },
      { slug: 'crucifixo_inclinado_halteres', sets: 3, reps: '10-12', restSec: 75 },
      { slug: 'desenvolvimento_halteres', sets: 3, reps: '8-12', restSec: 90 },
      { slug: 'elevacao_lateral_halteres', sets: 3, reps: '12-15', restSec: 60 },
      { slug: 'triceps_pulley_corda', sets: 3, reps: '10-12', restSec: 75 },
      { slug: 'triceps_frances_halter', sets: 3, reps: '10-12', restSec: 75 },
    ],
  },
  {
    key: 'pull_b',
    name: 'Treino B — Costas, Posteriores de Ombro e Bíceps',
    description: 'Puxadas, remadas e flexores de cotovelo.',
    category: 'strength',
    items: [
      { slug: 'puxada_frontal_aberta', sets: 4, reps: '8-12', restSec: 90 },
      { slug: 'remada_curvada_barra', sets: 4, reps: '6-10', restSec: 120 },
      { slug: 'remada_baixa_triangulo', sets: 3, reps: '10-12', restSec: 90 },
      { slug: 'face_pull', sets: 3, reps: '12-15', restSec: 60 },
      { slug: 'rosca_direta_barra', sets: 3, reps: '8-12', restSec: 75 },
      { slug: 'rosca_martelo', sets: 3, reps: '10-12', restSec: 75 },
    ],
  },
  {
    key: 'legs_c',
    name: 'Treino C — Pernas e Core',
    description: 'Quadríceps, posterior, panturrilha e abdômen.',
    category: 'strength',
    items: [
      { slug: 'agachamento_livre', sets: 4, reps: '6-10', restSec: 150 },
      { slug: 'leg_press_45', sets: 3, reps: '10-12', restSec: 120 },
      { slug: 'cadeira_extensora', sets: 3, reps: '12-15', restSec: 75 },
      { slug: 'terra_romeno', sets: 3, reps: '8-10', restSec: 120 },
      { slug: 'mesa_flexora', sets: 3, reps: '10-12', restSec: 75 },
      { slug: 'panturrilha_em_pe', sets: 4, reps: '12-15', restSec: 60 },
      { slug: 'prancha_isometrica', sets: 3, reps: '45s', durationSec: 45, restSec: 60 },
    ],
  },
  {
    key: 'mobility_flow',
    name: 'Rotina de Alongamento & Mobilidade',
    description: 'Fluxo rápido de 15 min para coluna, ombros, quadril e tornozelo.',
    category: 'mobility',
    items: [
      { slug: 'mob_gato_vaca', sets: 2, reps: '10 reps', restSec: 30 },
      { slug: 'mob_rotacao_toracica', sets: 2, reps: '8/lado', restSec: 30 },
      { slug: 'mob_ombro_bastao', sets: 2, reps: '10 reps', restSec: 30 },
      { slug: 'mob_quadril_90_90', sets: 2, reps: '10 reps', restSec: 30 },
      { slug: 'along_flexores_quadril', sets: 2, reps: '30s/lado', durationSec: 30, restSec: 30 },
      { slug: 'mob_tornozelo_parede', sets: 2, reps: '10/lado', restSec: 30 },
      { slug: 'along_postura_crianca', sets: 2, reps: '40s', durationSec: 40, restSec: 30 },
    ],
  },
];

export function instantiateStarterPreset(
  preset: StarterPreset,
  sortOrder: number,
  nowEpochMs = Date.now(),
): { template: WorkoutTemplateRecord; exercises: TemplateExerciseRecord[] } {
  const templateId = `tpl_starter_${preset.key}_${nowEpochMs}`;
  const template: WorkoutTemplateRecord = {
    id: templateId,
    name: preset.name,
    description: preset.description,
    defaultCategory: preset.category,
    sortOrder,
    updatedAtEpochMs: nowEpochMs,
  };
  const exercises: TemplateExerciseRecord[] = preset.items.map((item, idx) => ({
    id: `${templateId}_item_${idx}`,
    templateId,
    exerciseId: `seed_${item.slug}`,
    orderIndex: idx,
    supersetGroupId: item.supersetGroup ?? null,
    targetSetsCount: item.sets,
    targetRepsLabel: item.reps,
    targetDurationSec: item.durationSec ?? null,
    restSec: item.restSec ?? 90,
    notes: '',
  }));
  return { template, exercises };
}
