import { ArrowDown, ArrowUp, Copy, Download, Edit3, Play, Plus, Sparkles, Trash2, Upload } from 'lucide-react';
import { useMemo, useRef, useState } from 'react';
import { STARTER_WORKOUT_PRESETS, type StarterPreset } from '../../data/starterTemplates';
import {
  type ExerciseRecord,
  type TemplateExerciseRecord,
  WORKOUT_CATEGORY_LABELS,
  type WorkoutTemplateRecord,
} from '../../domain/models';
import { TemplateEditorModal } from './TemplateEditorModal';
import {
  exportTemplateToJson,
  exportTemplateToWhatsappText,
  importTemplateFromJson,
} from './templateTransfer';

interface TreinarTabProps {
  templates: WorkoutTemplateRecord[];
  templateExercises: TemplateExerciseRecord[];
  exercises: ExerciseRecord[];
  defaultRestSec: number;
  hasActiveSession: boolean;
  onResumeActive: () => void;
  onStartFreeWorkout: () => Promise<void>;
  onStartFromTemplate: (template: WorkoutTemplateRecord) => Promise<void>;
  onSaveTemplate: (template: WorkoutTemplateRecord, items: TemplateExerciseRecord[]) => Promise<void>;
  onDeleteTemplate: (templateId: string) => Promise<void>;
  onReorderTemplates: (orderedIds: string[]) => Promise<void>;
  onImportPreset: (preset: StarterPreset) => Promise<void>;
  onImportCustomExercises: (exercises: ExerciseRecord[]) => Promise<void>;
  onToast: (msg: string) => void;
}

export function TreinarTab({
  templates,
  templateExercises,
  exercises,
  defaultRestSec,
  hasActiveSession,
  onResumeActive,
  onStartFreeWorkout,
  onStartFromTemplate,
  onSaveTemplate,
  onDeleteTemplate,
  onReorderTemplates,
  onImportPreset,
  onImportCustomExercises,
  onToast,
}: TreinarTabProps) {
  const [editing, setEditing] = useState<WorkoutTemplateRecord | null>(null);
  const [showNew, setShowNew] = useState(false);
  const [showStarters, setShowStarters] = useState(false);
  const fileInputRef = useRef<HTMLInputElement | null>(null);

  const exercisesById = useMemo(() => new Map(exercises.map((e) => [e.id, e])), [exercises]);
  const sortedTemplates = useMemo(
    () => [...templates].sort((a, b) => a.sortOrder - b.sortOrder || b.updatedAtEpochMs - a.updatedAtEpochMs),
    [templates],
  );
  const itemsByTemplate = useMemo(() => {
    const map = new Map<string, TemplateExerciseRecord[]>();
    for (const te of templateExercises) {
      const list = map.get(te.templateId) ?? [];
      list.push(te);
      map.set(te.templateId, list);
    }
    return map;
  }, [templateExercises]);

  const handleExportJson = (tpl: WorkoutTemplateRecord) => {
    const items = itemsByTemplate.get(tpl.id) ?? [];
    const json = exportTemplateToJson(tpl, items, exercisesById);
    const blob = new Blob([json], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `${tpl.name.toLowerCase().replace(/[^a-z0-9]+/g, '_') || 'ficha'}.abafit-treino.json`;
    a.click();
    URL.revokeObjectURL(url);
    onToast('Ficha exportada em .abafit-treino.json');
  };

  const handleCopyWhatsapp = async (tpl: WorkoutTemplateRecord) => {
    const text = exportTemplateToWhatsappText(tpl, itemsByTemplate.get(tpl.id) ?? [], exercisesById);
    try {
      await navigator.clipboard.writeText(text);
      onToast('Texto da ficha copiado para compartilhar no WhatsApp.');
    } catch {
      onToast('Não foi possível copiar automaticamente.');
    }
  };

  const handleImportFile = async (file: File) => {
    try {
      const text = await file.text();
      const plan = importTemplateFromJson(text, exercises, sortedTemplates.length);
      if (plan.missingExercisesToCreate.length > 0) {
        await onImportCustomExercises(plan.missingExercisesToCreate);
      }
      await onSaveTemplate(plan.template, plan.items);
      onToast(`Ficha "${plan.template.name}" importada com sucesso!`);
    } catch (err) {
      onToast(err instanceof Error ? err.message : 'Erro ao importar ficha.');
    }
  };

  const moveTemplate = async (index: number, dir: -1 | 1) => {
    const target = index + dir;
    if (target < 0 || target >= sortedTemplates.length) return;
    const next = sortedTemplates.map((t) => t.id);
    const [moved] = next.splice(index, 1);
    next.splice(target, 0, moved);
    await onReorderTemplates(next);
  };

  return (
    <div className="stack-md">
      {hasActiveSession && (
        <button type="button" className="btn btn-primary btn-full" onClick={onResumeActive}>
          <Play size={18} />
          <span>Retomar treino em andamento</span>
        </button>
      )}

      <div className="card stack-sm">
        <div className="row-between">
          <div>
            <div style={{ fontWeight: 800, fontSize: 16 }}>Começar agora</div>
            <div className="tiny muted">Inicie livre ou escolha uma ficha abaixo</div>
          </div>
          <button type="button" className="btn btn-primary btn-sm" onClick={() => void onStartFreeWorkout()}>
            <Play size={16} />
            <span>Treino livre</span>
          </button>
        </div>
        <div className="row-wrap">
          <button type="button" className="btn btn-tonal btn-sm" onClick={() => setShowNew(true)}>
            <Plus size={16} />
            <span>Nova ficha</span>
          </button>
          <button type="button" className="btn btn-outline btn-sm" onClick={() => setShowStarters((v) => !v)}>
            <Sparkles size={16} />
            <span>Fichas prontas</span>
          </button>
          <button
            type="button"
            className="btn btn-outline btn-sm"
            onClick={() => fileInputRef.current?.click()}
          >
            <Upload size={16} />
            <span>Importar JSON</span>
          </button>
          <input
            ref={fileInputRef}
            type="file"
            accept=".json,application/json"
            style={{ display: 'none' }}
            onChange={(e) => {
              const f = e.target.files?.[0];
              if (f) void handleImportFile(f);
              e.target.value = '';
            }}
          />
        </div>
      </div>

      {showStarters && (
        <div className="card stack-sm">
          <div style={{ fontWeight: 800 }}>Modelos sugeridos</div>
          {STARTER_WORKOUT_PRESETS.map((preset) => (
            <div key={preset.key} className="row-between" style={{ padding: '6px 0', borderTop: '1px solid var(--border)' }}>
              <div style={{ minWidth: 0, flex: 1 }}>
                <div style={{ fontWeight: 700, fontSize: 14 }}>{preset.name}</div>
                <div className="tiny muted">{preset.description}</div>
              </div>
              <button
                type="button"
                className="btn btn-tonal btn-sm"
                onClick={() => {
                  void onImportPreset(preset);
                  setShowStarters(false);
                }}
              >
                Usar
              </button>
            </div>
          ))}
        </div>
      )}

      <div className="row-between">
        <h2 className="section-title">Minhas fichas ({sortedTemplates.length})</h2>
      </div>

      {sortedTemplates.length === 0 ? (
        <div className="card empty-state">
          <p style={{ margin: 0 }}>
            Você ainda não criou fichas. Toque em <strong>Fichas prontas</strong> para importar um treino ABC ou crie sua própria ficha.
          </p>
        </div>
      ) : (
        <div className="stack-sm">
          {sortedTemplates.map((tpl, idx) => {
            const items = itemsByTemplate.get(tpl.id) ?? [];
            return (
              <div key={tpl.id} className="card stack-sm">
                <div className="row-between" style={{ alignItems: 'flex-start' }}>
                  <div style={{ minWidth: 0, flex: 1 }}>
                    <div style={{ fontWeight: 800, fontSize: 16 }}>{tpl.name}</div>
                    {tpl.description && <div className="tiny muted">{tpl.description}</div>}
                    <div className="row-wrap" style={{ marginTop: 6 }}>
                      <span className="badge badge-primary">{WORKOUT_CATEGORY_LABELS[tpl.defaultCategory]}</span>
                      <span className="badge">{items.length} exercício(s)</span>
                    </div>
                  </div>
                  <div className="row" style={{ gap: 0 }}>
                    <button
                      type="button"
                      className="icon-btn"
                      aria-label="Mover ficha para cima"
                      disabled={idx === 0}
                      onClick={() => void moveTemplate(idx, -1)}
                    >
                      <ArrowUp size={16} />
                    </button>
                    <button
                      type="button"
                      className="icon-btn"
                      aria-label="Mover ficha para baixo"
                      disabled={idx === sortedTemplates.length - 1}
                      onClick={() => void moveTemplate(idx, 1)}
                    >
                      <ArrowDown size={16} />
                    </button>
                  </div>
                </div>

                <div className="row-wrap">
                  <button
                    type="button"
                    className="btn btn-primary btn-sm"
                    style={{ flex: 1 }}
                    onClick={() => void onStartFromTemplate(tpl)}
                  >
                    <Play size={16} />
                    <span>Iniciar</span>
                  </button>
                  <button type="button" className="icon-btn" aria-label="Editar ficha" onClick={() => setEditing(tpl)}>
                    <Edit3 size={18} />
                  </button>
                  <button type="button" className="icon-btn" aria-label="Exportar JSON" onClick={() => handleExportJson(tpl)}>
                    <Download size={18} />
                  </button>
                  <button
                    type="button"
                    className="icon-btn"
                    aria-label="Copiar texto WhatsApp"
                    onClick={() => void handleCopyWhatsapp(tpl)}
                  >
                    <Copy size={18} />
                  </button>
                  <button
                    type="button"
                    className="icon-btn"
                    aria-label="Excluir ficha"
                    onClick={() => {
                      if (window.confirm(`Excluir a ficha "${tpl.name}"?`)) {
                        void onDeleteTemplate(tpl.id);
                      }
                    }}
                  >
                    <Trash2 size={18} color="var(--failure)" />
                  </button>
                </div>
              </div>
            );
          })}
        </div>
      )}

      {(showNew || editing) && (
        <TemplateEditorModal
          existingTemplate={editing}
          existingItems={editing ? itemsByTemplate.get(editing.id) ?? [] : []}
          exercises={exercises}
          defaultRestSec={defaultRestSec}
          onClose={() => {
            setShowNew(false);
            setEditing(null);
          }}
          onSave={onSaveTemplate}
        />
      )}
    </div>
  );
}
