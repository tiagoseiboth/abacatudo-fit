import { createUuid, formatDurationMmSs, normalizeSearchText } from '../../domain/calculators';
import type {
  ExerciseRecord,
  MuscleGroup,
  TemplateExerciseRecord,
  TrackingType,
  WorkoutCategory,
  WorkoutTemplateRecord,
} from '../../domain/models';

export interface SharedTemplateExerciseDto {
  slug: string;
  name: string;
  primaryMuscle: string;
  equipment: string;
  trackingType: string;
  supersetGroupId?: string | null;
  targetSetsCount: number;
  targetRepsLabel: string;
  targetDurationSec?: number | null;
  restSec: number;
  notes?: string;
}

export interface SharedTemplateEnvelope {
  schemaVersion: number;
  app: string;
  name: string;
  description: string;
  defaultCategory: string;
  exercises: SharedTemplateExerciseDto[];
}

export interface ImportedTemplatePlan {
  template: WorkoutTemplateRecord;
  items: TemplateExerciseRecord[];
  missingExercisesToCreate: ExerciseRecord[];
}

export function exportTemplateToJson(
  template: WorkoutTemplateRecord,
  items: TemplateExerciseRecord[],
  exercisesById: Map<string, ExerciseRecord>,
): string {
  const sorted = [...items].sort((a, b) => a.orderIndex - b.orderIndex);
  const envelope: SharedTemplateEnvelope = {
    schemaVersion: 1,
    app: 'abacatudo_fit',
    name: template.name.trim(),
    description: template.description.trim(),
    defaultCategory: template.defaultCategory,
    exercises: sorted
      .map((item) => {
        const ex = exercisesById.get(item.exerciseId);
        if (!ex) return null;
        return {
          slug: ex.slug,
          name: ex.name,
          primaryMuscle: ex.primaryMuscle,
          equipment: ex.equipment,
          trackingType: ex.trackingType,
          supersetGroupId: item.supersetGroupId,
          targetSetsCount: item.targetSetsCount,
          targetRepsLabel: item.targetRepsLabel,
          targetDurationSec: item.targetDurationSec,
          restSec: item.restSec,
          notes: item.notes,
        } satisfies SharedTemplateExerciseDto;
      })
      .filter((x): x is NonNullable<typeof x> => x !== null),
  };
  return JSON.stringify(envelope, null, 2);
}

export function exportTemplateToWhatsappText(
  template: WorkoutTemplateRecord,
  items: TemplateExerciseRecord[],
  exercisesById: Map<string, ExerciseRecord>,
): string {
  const lines: string[] = [];
  lines.push(`🏋️ *${template.name}*`);
  if (template.description.trim()) {
    lines.push(template.description.trim());
  }
  lines.push('');
  const sorted = [...items].sort((a, b) => a.orderIndex - b.orderIndex);
  sorted.forEach((item, idx) => {
    const ex = exercisesById.get(item.exerciseId);
    const name = ex?.name ?? 'Exercício';
    const target =
      item.targetDurationSec && item.targetDurationSec > 0
        ? `${item.targetSetsCount}×${formatDurationMmSs(item.targetDurationSec)}`
        : `${item.targetSetsCount}×${item.targetRepsLabel}`;
    const ss = item.supersetGroupId?.trim() ? ' [Bi-set]' : '';
    lines.push(`${idx + 1}. ${name} — ${target} (descanso ${item.restSec}s)${ss}`);
    if (item.notes.trim()) {
      lines.push(`   ↳ ${item.notes.trim()}`);
    }
  });
  lines.push('');
  lines.push('Criado no Abacatudo Fit');
  return lines.join('\n');
}

export function importTemplateFromJson(
  rawJson: string,
  existingExercises: ExerciseRecord[],
  sortOrder = 0,
  nowEpochMs = Date.now(),
): ImportedTemplatePlan {
  const clean = rawJson.replace(/^\uFEFF/, '').trim();
  if (!clean) {
    throw new Error('Arquivo ou texto de ficha vazio.');
  }
  let parsed: Partial<SharedTemplateEnvelope>;
  try {
    parsed = JSON.parse(clean) as Partial<SharedTemplateEnvelope>;
  } catch {
    throw new Error('Formato de ficha JSON inválido.');
  }
  if (!parsed.name?.trim() || !Array.isArray(parsed.exercises) || parsed.exercises.length === 0) {
    throw new Error('A ficha precisa ter nome e ao menos 1 exercício.');
  }

  const bySlug = new Map(existingExercises.map((e) => [e.slug.toLowerCase(), e]));
  const byNormName = new Map(existingExercises.map((e) => [normalizeSearchText(e.name), e]));
  const newCustomByKey = new Map<string, ExerciseRecord>();
  const templateId = createUuid('tpl_imp');

  const items: TemplateExerciseRecord[] = parsed.exercises.map((dto, idx) => {
    const cleanSlug = (dto.slug ?? '').trim().toLowerCase();
    const cleanNorm = normalizeSearchText(dto.name ?? '');
    const matched = bySlug.get(cleanSlug) ?? byNormName.get(cleanNorm) ?? newCustomByKey.get(cleanNorm);

    let exercise = matched;
    if (!exercise) {
      const customId = createUuid('custom');
      const slug = `${cleanSlug || cleanNorm.replace(/[^a-z0-9]+/g, '_') || 'ex'}_${customId.slice(-6)}`;
      exercise = {
        id: customId,
        slug,
        name: (dto.name ?? 'Exercício importado').trim().slice(0, 100),
        primaryMuscle: ((dto.primaryMuscle ?? 'chest') as MuscleGroup) || 'chest',
        secondaryMuscles: [],
        equipment: (dto.equipment ?? '').trim() || 'Livre',
        trackingType: ((dto.trackingType ?? 'weight_reps') as TrackingType) || 'weight_reps',
        illustrationKey: 'squat',
        viewPairType: 'lateral_front',
        instructionsText: 'Exercício importado de ficha compartilhada.',
        commonMistakesText: '',
        defaultRestSec: Math.max(15, Math.min(600, dto.restSec ?? 90)),
        externalVideoUrl: null,
        notes: '',
        isCustom: true,
        isFavorite: false,
        isArchived: false,
        updatedAtEpochMs: nowEpochMs,
      };
      newCustomByKey.set(cleanNorm, exercise);
    }

    return {
      id: `${templateId}_${idx}`,
      templateId,
      exerciseId: exercise.id,
      orderIndex: idx,
      supersetGroupId: dto.supersetGroupId?.trim() || null,
      targetSetsCount: Math.max(1, Math.min(20, dto.targetSetsCount ?? 3)),
      targetRepsLabel: (dto.targetRepsLabel || '8-12').slice(0, 24),
      targetDurationSec: dto.targetDurationSec && dto.targetDurationSec > 0 ? dto.targetDurationSec : null,
      restSec: Math.max(10, Math.min(600, dto.restSec ?? 90)),
      notes: (dto.notes ?? '').trim().slice(0, 200),
    };
  });

  const template: WorkoutTemplateRecord = {
    id: templateId,
    name: parsed.name.trim().slice(0, 80),
    description: (parsed.description ?? '').trim().slice(0, 240),
    defaultCategory: ((parsed.defaultCategory ?? 'strength') as WorkoutCategory) || 'strength',
    sortOrder,
    updatedAtEpochMs: nowEpochMs,
  };

  return {
    template,
    items,
    missingExercisesToCreate: Array.from(newCustomByKey.values()),
  };
}
