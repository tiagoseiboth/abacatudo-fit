import { Check, Sparkles, Trash2, X } from 'lucide-react';
import { useState } from 'react';
import type { GeneratedWorkoutDay, GeneratedWorkoutPlan, WorkoutGeneratorRequest, EquipmentProfile, ExperienceLevel, WorkoutGoalOption } from '../../domain/offlineWorkoutGenerator';
import { generateWorkoutPlanHybrid } from '../../data/remote/aiWorkoutClient';
import { type ExerciseRecord, MUSCLE_GROUP_LABELS } from '../../domain/models';

interface AiWorkoutWizardModalProps {
  exercises: ExerciseRecord[];
  accessToken: string | null;
  onClose: () => void;
  onSavePlan: (plan: GeneratedWorkoutPlan) => Promise<void>;
}

const GOAL_OPTIONS: Array<{ id: WorkoutGoalOption; label: string }> = [
  { id: 'hypertrophy', label: 'Hipertrofia' },
  { id: 'strength', label: 'Força' },
  { id: 'conditioning', label: 'Condicionamento' },
  { id: 'mobility', label: 'Mobilidade' },
];

const LEVEL_OPTIONS: Array<{ id: ExperienceLevel; label: string }> = [
  { id: 'beginner', label: 'Iniciante' },
  { id: 'intermediate', label: 'Intermediário' },
  { id: 'advanced', label: 'Avançado' },
];

const EQUIPMENT_OPTIONS: Array<{ id: EquipmentProfile; label: string }> = [
  { id: 'full_gym', label: 'Academia completa' },
  { id: 'dumbbells_bench', label: 'Halteres e banco' },
  { id: 'bodyweight', label: 'Peso corporal' },
  { id: 'machines_cables', label: 'Máquinas e polia' },
];

const DURATION_OPTIONS: Array<30 | 45 | 60 | 75> = [30, 45, 60, 75];

export function AiWorkoutWizardModal({
  exercises,
  accessToken,
  onClose,
  onSavePlan,
}: AiWorkoutWizardModalProps) {
  const [goal, setGoal] = useState<WorkoutGoalOption>('hypertrophy');
  const [level, setLevel] = useState<ExperienceLevel>('intermediate');
  const [daysPerWeek, setDaysPerWeek] = useState<number>(3);
  const [durationMin, setDurationMin] = useState<30 | 45 | 60 | 75>(60);
  const [equipment, setEquipment] = useState<EquipmentProfile>('full_gym');
  const [focusNote, setFocusNote] = useState('');
  const [generating, setGenerating] = useState(false);
  const [saving, setSaving] = useState(false);
  const [plan, setPlan] = useState<GeneratedWorkoutPlan | null>(null);

  const handleGenerate = async () => {
    setGenerating(true);
    try {
      const req: WorkoutGeneratorRequest = {
        goal,
        level,
        daysPerWeek,
        durationMin,
        equipment,
        focusNote: focusNote.trim() || undefined,
      };
      const result = await generateWorkoutPlanHybrid(req, exercises, accessToken);
      setPlan(result);
    } finally {
      setGenerating(false);
    }
  };

  const removeExerciseFromDay = (dayIdx: number, exIdx: number) => {
    setPlan((prev) => {
      if (!prev) return prev;
      const days: GeneratedWorkoutDay[] = prev.days.map((d, i) =>
        i !== dayIdx ? d : { ...d, exercises: d.exercises.filter((_, j) => j !== exIdx) },
      );
      return { ...prev, days: days.filter((d) => d.exercises.length > 0) };
    });
  };

  const handleSave = async () => {
    if (!plan || plan.days.length === 0) return;
    setSaving(true);
    try {
      await onSavePlan(plan);
      onClose();
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="modal-backdrop" role="dialog" aria-modal="true" aria-labelledby="ai-wizard-title">
      <div className="modal-sheet modal-fullscreen">
        <div className="modal-header">
          <h2 id="ai-wizard-title" className="row">
            <Sparkles size={18} color="var(--primary)" />
            <span>Gerar ficha inteligente</span>
          </h2>
          <button type="button" className="icon-btn" onClick={onClose} aria-label="Fechar">
            <X size={20} />
          </button>
        </div>

        <div className="modal-body stack-md">
          {!plan ? (
            <>
              <div className="field">
                <label>Objetivo</label>
                <div className="row-wrap">
                  {GOAL_OPTIONS.map((o) => (
                    <button
                      key={o.id}
                      type="button"
                      className={`chip${goal === o.id ? ' active' : ''}`}
                      onClick={() => setGoal(o.id)}
                    >
                      {o.label}
                    </button>
                  ))}
                </div>
              </div>

              <div className="field">
                <label>Nível</label>
                <div className="segmented">
                  {LEVEL_OPTIONS.map((o) => (
                    <button
                      key={o.id}
                      type="button"
                      className={level === o.id ? 'active' : ''}
                      onClick={() => setLevel(o.id)}
                    >
                      {o.label}
                    </button>
                  ))}
                </div>
              </div>

              <div className="field">
                <label>Dias por semana</label>
                <div className="row-wrap">
                  {[2, 3, 4, 5, 6].map((d) => (
                    <button
                      key={d}
                      type="button"
                      className={`chip${daysPerWeek === d ? ' active' : ''}`}
                      onClick={() => setDaysPerWeek(d)}
                    >
                      {d}x
                    </button>
                  ))}
                </div>
              </div>

              <div className="field">
                <label>Duração por treino</label>
                <div className="row-wrap">
                  {DURATION_OPTIONS.map((m) => (
                    <button
                      key={m}
                      type="button"
                      className={`chip${durationMin === m ? ' active' : ''}`}
                      onClick={() => setDurationMin(m)}
                    >
                      {m} min
                    </button>
                  ))}
                </div>
              </div>

              <div className="field">
                <label>Equipamentos disponíveis</label>
                <div className="row-wrap">
                  {EQUIPMENT_OPTIONS.map((o) => (
                    <button
                      key={o.id}
                      type="button"
                      className={`chip${equipment === o.id ? ' active' : ''}`}
                      onClick={() => setEquipment(o.id)}
                    >
                      {o.label}
                    </button>
                  ))}
                </div>
              </div>

              <div className="field">
                <label htmlFor="ai-focus-note">Foco opcional (ex.: costas, glúteos, halter)</label>
                <input
                  id="ai-focus-note"
                  className="input"
                  placeholder="Deixe vazio para divisão equilibrada"
                  value={focusNote}
                  onChange={(e) => setFocusNote(e.target.value)}
                />
              </div>

              <button
                type="button"
                className="btn btn-primary btn-full"
                disabled={generating}
                onClick={() => void handleGenerate()}
              >
                <Sparkles size={18} />
                <span>{generating ? 'Montando divisão...' : 'Gerar divisão recomendada'}</span>
              </button>
            </>
          ) : (
            <>
              {plan.notice && (
                <div className="alert-box warning" role="status">
                  {plan.notice}
                </div>
              )}
              <div className="card stack-sm">
                <div style={{ fontWeight: 800, fontSize: 16 }}>{plan.splitLabel}</div>
                <div className="small muted">{plan.rationale}</div>
              </div>

              {plan.days.map((day, dIdx) => (
                <div key={`${day.name}-${dIdx}`} className="card stack-sm">
                  <div>
                    <div style={{ fontWeight: 800 }}>{day.name}</div>
                    <div className="tiny muted">{day.description}</div>
                  </div>
                  {day.exercises.map((ex, eIdx) => (
                    <div
                      key={`${ex.slug}-${eIdx}`}
                      className="row-between"
                      style={{ paddingTop: 6, borderTop: '1px solid var(--border)' }}
                    >
                      <div style={{ minWidth: 0, flex: 1 }}>
                        <div style={{ fontWeight: 700, fontSize: 14 }}>{ex.name}</div>
                        <div className="tiny muted">
                          {MUSCLE_GROUP_LABELS[ex.primaryMuscle]} · {ex.targetSetsCount}×{ex.targetRepsLabel} · desc. {ex.restSec}s
                        </div>
                      </div>
                      <button
                        type="button"
                        className="icon-btn"
                        aria-label={`Remover ${ex.name}`}
                        onClick={() => removeExerciseFromDay(dIdx, eIdx)}
                      >
                        <Trash2 size={16} color="var(--failure)" />
                      </button>
                    </div>
                  ))}
                </div>
              ))}

              <div className="stack-sm">
                <button
                  type="button"
                  className="btn btn-primary btn-full"
                  disabled={saving || plan.days.length === 0}
                  onClick={() => void handleSave()}
                >
                  <Check size={18} />
                  <span>{saving ? 'Salvando fichas...' : `Salvar ${plan.days.length} ficha(s)`}</span>
                </button>
                <button
                  type="button"
                  className="btn btn-outline btn-full"
                  onClick={() => setPlan(null)}
                >
                  Ajustar parâmetros e gerar novamente
                </button>
              </div>
            </>
          )}
        </div>
      </div>
    </div>
  );
}
