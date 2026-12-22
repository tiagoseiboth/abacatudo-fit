import { ArrowDown, ArrowUp, Plus, Trash2, X } from 'lucide-react';
import { useMemo, useState, type FormEvent } from 'react';
import { createUuid, normalizeSearchText } from '../../domain/calculators';
import {
  type ExerciseRecord,
  MUSCLE_GROUP_LABELS,
  type TemplateExerciseRecord,
  type WorkoutCategory,
  WORKOUT_CATEGORY_LABELS,
  type WorkoutTemplateRecord,
} from '../../domain/models';

interface DraftItem {
  key: string;
  exerciseId: string;
  supersetGroupId: string;
  targetSetsCount: number;
  targetRepsLabel: string;
  targetDurationSec: number | null;
  restSec: number;
  notes: string;
}

interface TemplateEditorModalProps {
  existingTemplate?: WorkoutTemplateRecord | null;
  existingItems?: TemplateExerciseRecord[];
  exercises: ExerciseRecord[];
  defaultRestSec: number;
  onClose: () => void;
  onSave: (template: WorkoutTemplateRecord, items: TemplateExerciseRecord[]) => Promise<void>;
}

const CATEGORIES: WorkoutCategory[] = ['strength', 'cardio', 'running', 'sport', 'mobility', 'other'];

export function TemplateEditorModal({
  existingTemplate,
  existingItems = [],
  exercises,
  defaultRestSec,
  onClose,
  onSave,
}: TemplateEditorModalProps) {
  const [name, setName] = useState(existingTemplate?.name ?? '');
  const [description, setDescription] = useState(existingTemplate?.description ?? '');
  const [category, setCategory] = useState<WorkoutCategory>(existingTemplate?.defaultCategory ?? 'strength');
  const [items, setItems] = useState<DraftItem[]>(() =>
    [...existingItems]
      .sort((a, b) => a.orderIndex - b.orderIndex)
      .map((item) => ({
        key: item.id,
        exerciseId: item.exerciseId,
        supersetGroupId: item.supersetGroupId ?? '',
        targetSetsCount: item.targetSetsCount,
        targetRepsLabel: item.targetRepsLabel,
        targetDurationSec: item.targetDurationSec,
        restSec: item.restSec,
        notes: item.notes,
      })),
  );
  const [pickerOpen, setPickerOpen] = useState(false);
  const [pickerQuery, setPickerQuery] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  const exercisesById = useMemo(() => new Map(exercises.map((e) => [e.id, e])), [exercises]);

  const pickerResults = useMemo(() => {
    const norm = normalizeSearchText(pickerQuery);
    return exercises
      .filter((e) => !e.isArchived)
      .filter((e) => {
        if (!norm) return true;
        return (
          normalizeSearchText(e.name).includes(norm) ||
          normalizeSearchText(MUSCLE_GROUP_LABELS[e.primaryMuscle]).includes(norm)
        );
      })
      .sort((a, b) => a.name.localeCompare(b.name, 'pt-BR'));
  }, [exercises, pickerQuery]);

  const moveItem = (index: number, dir: -1 | 1) => {
    const target = index + dir;
    if (target < 0 || target >= items.length) return;
    setItems((prev) => {
      const next = [...prev];
      const [moved] = next.splice(index, 1);
      next.splice(target, 0, moved);
      return next;
    });
  };

  const addExercise = (ex: ExerciseRecord) => {
    setItems((prev) => [
      ...prev,
      {
        key: createUuid('draft'),
        exerciseId: ex.id,
        supersetGroupId: '',
        targetSetsCount: 3,
        targetRepsLabel: ex.trackingType === 'duration_only' ? '45s' : '8-12',
        targetDurationSec: ex.trackingType === 'duration_only' ? 45 : null,
        restSec: ex.defaultRestSec || defaultRestSec,
        notes: '',
      },
    ]);
    setPickerOpen(false);
    setPickerQuery('');
  };

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    if (!name.trim()) {
      setError('Dê um nome para a ficha.');
      return;
    }
    if (items.length === 0) {
      setError('Adicione pelo menos 1 exercício.');
      return;
    }
    setSaving(true);
    try {
      const now = Date.now();
      const templateId = existingTemplate?.id ?? createUuid('tpl');
      const template: WorkoutTemplateRecord = {
        id: templateId,
        name: name.trim(),
        description: description.trim(),
        defaultCategory: category,
        sortOrder: existingTemplate?.sortOrder ?? 0,
        updatedAtEpochMs: now,
      };
      const outItems: TemplateExerciseRecord[] = items.map((d, idx) => ({
        id: `${templateId}_item_${idx}_${d.key.slice(-4)}`,
        templateId,
        exerciseId: d.exerciseId,
        orderIndex: idx,
        supersetGroupId: d.supersetGroupId.trim() || null,
        targetSetsCount: Math.max(1, Math.min(20, d.targetSetsCount)),
        targetRepsLabel: d.targetRepsLabel.trim() || '8-12',
        targetDurationSec: d.targetDurationSec,
        restSec: Math.max(10, Math.min(600, d.restSec)),
        notes: d.notes.trim(),
      }));
      await onSave(template, outItems);
      onClose();
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="modal-backdrop" role="dialog" aria-modal="true" aria-labelledby="tpl-editor-title">
      <div className="modal-sheet modal-fullscreen">
        <div className="modal-header">
          <h2 id="tpl-editor-title">{existingTemplate ? 'Editar ficha' : 'Nova ficha'}</h2>
          <button type="button" className="icon-btn" onClick={onClose} aria-label="Fechar">
            <X size={22} />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="modal-body stack-md">
          <div className="field">
            <label htmlFor="tpl-name">Nome da ficha</label>
            <input
              id="tpl-name"
              className="input"
              placeholder="Ex.: Treino A — Superiores"
              value={name}
              onChange={(e) => setName(e.target.value)}
            />
          </div>

          <div className="field">
            <label htmlFor="tpl-desc">Descrição (opcional)</label>
            <input
              id="tpl-desc"
              className="input"
              placeholder="Foco, objetivo ou observação"
              value={description}
              onChange={(e) => setDescription(e.target.value)}
            />
          </div>

          <div className="field">
            <label htmlFor="tpl-cat">Categoria</label>
            <select
              id="tpl-cat"
              className="select"
              value={category}
              onChange={(e) => setCategory(e.target.value as WorkoutCategory)}
            >
              {CATEGORIES.map((c) => (
                <option key={c} value={c}>
                  {WORKOUT_CATEGORY_LABELS[c]}
                </option>
              ))}
            </select>
          </div>

          <div className="row-between">
            <h3 className="section-title">Exercícios ({items.length})</h3>
            <button type="button" className="btn btn-tonal btn-sm" onClick={() => setPickerOpen(true)}>
              <Plus size={16} />
              <span>Adicionar</span>
            </button>
          </div>

          {items.map((item, idx) => {
            const ex = exercisesById.get(item.exerciseId);
            return (
              <div key={item.key} className="card stack-sm">
                <div className="row-between">
                  <div style={{ fontWeight: 700, flex: 1, minWidth: 0 }}>
                    {idx + 1}. {ex?.name ?? 'Exercício'}
                  </div>
                  <div className="row" style={{ gap: 2 }}>
                    <button
                      type="button"
                      className="icon-btn"
                      onClick={() => moveItem(idx, -1)}
                      disabled={idx === 0}
                      aria-label="Mover para cima"
                    >
                      <ArrowUp size={16} />
                    </button>
                    <button
                      type="button"
                      className="icon-btn"
                      onClick={() => moveItem(idx, 1)}
                      disabled={idx === items.length - 1}
                      aria-label="Mover para baixo"
                    >
                      <ArrowDown size={16} />
                    </button>
                    <button
                      type="button"
                      className="icon-btn"
                      onClick={() => setItems((prev) => prev.filter((x) => x.key !== item.key))}
                      aria-label="Remover exercício"
                    >
                      <Trash2 size={16} color="var(--failure)" />
                    </button>
                  </div>
                </div>

                <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr 1fr', gap: 8 }}>
                  <div className="field">
                    <label>Séries</label>
                    <input
                      className="input"
                      type="number"
                      inputMode="numeric"
                      min={1}
                      max={20}
                      value={item.targetSetsCount}
                      onChange={(e) =>
                        setItems((prev) =>
                          prev.map((x) =>
                            x.key === item.key ? { ...x, targetSetsCount: Number(e.target.value) || 1 } : x,
                          ),
                        )
                      }
                    />
                  </div>
                  <div className="field">
                    <label>Reps</label>
                    <input
                      className="input"
                      value={item.targetRepsLabel}
                      onChange={(e) =>
                        setItems((prev) =>
                          prev.map((x) => (x.key === item.key ? { ...x, targetRepsLabel: e.target.value } : x)),
                        )
                      }
                    />
                  </div>
                  <div className="field">
                    <label>Desc. (s)</label>
                    <input
                      className="input"
                      type="number"
                      inputMode="numeric"
                      min={10}
                      max={600}
                      value={item.restSec}
                      onChange={(e) =>
                        setItems((prev) =>
                          prev.map((x) => (x.key === item.key ? { ...x, restSec: Number(e.target.value) || 60 } : x)),
                        )
                      }
                    />
                  </div>
                </div>

                <div className="field">
                  <label>Grupo Bi-set (ex.: A, B — opcional)</label>
                  <input
                    className="input"
                    placeholder="Deixe vazio para exercício isolado"
                    value={item.supersetGroupId}
                    onChange={(e) =>
                      setItems((prev) =>
                        prev.map((x) => (x.key === item.key ? { ...x, supersetGroupId: e.target.value } : x)),
                      )
                    }
                  />
                </div>
              </div>
            );
          })}

          {error && <div className="alert-box error">{error}</div>}

          <button type="submit" className="btn btn-primary btn-full" disabled={saving}>
            {saving ? 'Salvando...' : 'Salvar ficha'}
          </button>
        </form>

        {pickerOpen && (
          <div className="modal-backdrop" role="dialog" aria-modal="true" aria-label="Escolher exercício">
            <div className="modal-sheet modal-fullscreen">
              <div className="modal-header">
                <h2>Adicionar exercício</h2>
                <button type="button" className="icon-btn" onClick={() => setPickerOpen(false)} aria-label="Fechar">
                  <X size={20} />
                </button>
              </div>
              <div className="modal-body stack-sm">
                <input
                  type="search"
                  className="input"
                  placeholder="Buscar exercício..."
                  value={pickerQuery}
                  onChange={(e) => setPickerQuery(e.target.value)}
                />
                {pickerResults.map((ex) => (
                  <button
                    key={ex.id}
                    type="button"
                    className="card row-between"
                    style={{ textAlign: 'left', width: '100%' }}
                    onClick={() => addExercise(ex)}
                  >
                    <div>
                      <div style={{ fontWeight: 700 }}>{ex.name}</div>
                      <div className="tiny muted">
                        {MUSCLE_GROUP_LABELS[ex.primaryMuscle]} · {ex.equipment}
                      </div>
                    </div>
                    <Plus size={18} color="var(--primary)" />
                  </button>
                ))}
              </div>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
