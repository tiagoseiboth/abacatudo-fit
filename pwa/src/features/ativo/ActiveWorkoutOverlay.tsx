import { Box, Check, ChevronDown, Plus, Trash2, X } from 'lucide-react';
import { useEffect, useMemo, useState } from 'react';
import type { SupabaseSocialClient } from '../../data/remote/supabaseSocialClient';
import { formatDurationMmSs, normalizeSearchText } from '../../domain/calculators';
import {
  type ExerciseRecord,
  MUSCLE_GROUP_LABELS,
  type SessionExerciseRecord,
  type SessionSetRecord,
  SET_TYPE_META,
  SET_TYPES,
  type SetType,
  type WorkoutSessionRecord,
} from '../../domain/models';
import { type RestTimerSnapshot } from '../../domain/restTimer';
import { unlockRestAudio } from '../../domain/webAudioAlert';
import { ExerciseDetailModal } from '../exercicios/ExerciseDetailModal';
import { FinishWorkoutModal, type FinishWorkoutPayload } from './FinishWorkoutModal';
import { RestTimerBar } from './RestTimerBar';

interface ActiveWorkoutOverlayProps {
  session: WorkoutSessionRecord;
  sessionExercises: SessionExerciseRecord[];
  sessionSets: SessionSetRecord[];
  exercises: ExerciseRecord[];
  showRpeDefault: boolean;
  restSoundEnabled: boolean;
  timer: RestTimerSnapshot;
  socialClient: SupabaseSocialClient;
  onMinimize: () => void;
  onDiscard: () => Promise<void>;
  onAddExercise: (ex: ExerciseRecord) => Promise<void>;
  onAddSet: (sessionExerciseId: string) => Promise<void>;
  onUpdateSet: (setId: string, patch: Partial<SessionSetRecord>, triggerTimerForEx?: SessionExerciseRecord) => Promise<void>;
  onDeleteSet: (setId: string) => Promise<void>;
  onSaveExerciseNotes: (exerciseId: string, notes: string) => Promise<void>;
  onAdjustTimer: (deltaSec: number) => void;
  onSkipTimer: () => void;
  onFinish: (payload: FinishWorkoutPayload) => Promise<void>;
}

function nextSetType(current: SetType): SetType {
  const idx = SET_TYPES.indexOf(current);
  return SET_TYPES[(idx + 1) % SET_TYPES.length];
}

export function ActiveWorkoutOverlay({
  session,
  sessionExercises,
  sessionSets,
  exercises,
  showRpeDefault,
  restSoundEnabled,
  timer,
  socialClient,
  onMinimize,
  onDiscard,
  onAddExercise,
  onAddSet,
  onUpdateSet,
  onDeleteSet,
  onSaveExerciseNotes,
  onAdjustTimer,
  onSkipTimer,
  onFinish,
}: ActiveWorkoutOverlayProps) {
  const [elapsedSec, setElapsedSec] = useState(() =>
    Math.max(0, Math.floor((Date.now() - session.startedAtEpochMs) / 1000)),
  );
  const [showRpe, setShowRpe] = useState(showRpeDefault);
  const [pickerOpen, setPickerOpen] = useState(false);
  const [pickerQuery, setPickerQuery] = useState('');
  const [viewerExercise, setViewerExercise] = useState<ExerciseRecord | null>(null);
  const [showFinish, setShowFinish] = useState(false);

  useEffect(() => {
    const id = window.setInterval(() => {
      setElapsedSec(Math.max(0, Math.floor((Date.now() - session.startedAtEpochMs) / 1000)));
    }, 1000);
    return () => window.clearInterval(id);
  }, [session.startedAtEpochMs]);

  const exercisesById = useMemo(() => new Map(exercises.map((e) => [e.id, e])), [exercises]);
  const sortedExercises = useMemo(
    () => [...sessionExercises].sort((a, b) => a.orderIndex - b.orderIndex),
    [sessionExercises],
  );
  const setsByEx = useMemo(() => {
    const map = new Map<string, SessionSetRecord[]>();
    for (const s of sessionSets) {
      const list = map.get(s.sessionExerciseId) ?? [];
      list.push(s);
      map.set(s.sessionExerciseId, list);
    }
    for (const list of map.values()) {
      list.sort((a, b) => a.orderIndex - b.orderIndex);
    }
    return map;
  }, [sessionSets]);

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

  return (
    <div
      className="modal-sheet modal-fullscreen"
      style={{ position: 'fixed', inset: 0, zIndex: 55, maxWidth: 'none' }}
      onPointerDown={() => unlockRestAudio()}
    >
      <div className="modal-header">
        <button type="button" className="icon-btn" onClick={onMinimize} aria-label="Minimizar treino">
          <ChevronDown size={22} />
        </button>
        <div style={{ flex: 1, minWidth: 0, textAlign: 'center' }}>
          <div style={{ fontWeight: 800, fontSize: 15, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
            {session.title}
          </div>
          <div className="tiny muted" style={{ fontVariantNumeric: 'tabular-nums' }}>
            {formatDurationMmSs(elapsedSec)}
          </div>
        </div>
        <button type="button" className="btn btn-primary btn-sm" onClick={() => setShowFinish(true)}>
          Concluir
        </button>
      </div>

      <div className="modal-body stack-md">
        <div className="row-between">
          <button
            type="button"
            className={`chip${showRpe ? ' active' : ''}`}
            onClick={() => setShowRpe((v) => !v)}
          >
            {showRpe ? 'Ocultar RPE' : 'Mostrar RPE'}
          </button>
          <button
            type="button"
            className="btn btn-outline btn-sm"
            onClick={() => {
              if (window.confirm('Descartar este treino em andamento?')) {
                void onDiscard();
              }
            }}
          >
            <Trash2 size={15} color="var(--failure)" />
            <span>Descartar</span>
          </button>
        </div>

        {sortedExercises.map((se) => {
          const catalogEx = se.exerciseId ? exercisesById.get(se.exerciseId) : undefined;
          const sets = setsByEx.get(se.id) ?? [];
          const isDuration = se.trackingTypeSnapshot === 'duration_only' || se.trackingTypeSnapshot === 'duration_distance';

          return (
            <div
              key={se.id}
              className="card stack-sm"
              style={
                se.supersetGroupId
                  ? { borderLeft: '4px solid var(--primary)', paddingLeft: 12 }
                  : undefined
              }
            >
              <div className="row-between">
                <div style={{ minWidth: 0, flex: 1 }}>
                  <div style={{ fontWeight: 800, fontSize: 15 }}>
                    {se.exerciseNameSnapshot}
                    {se.supersetGroupId && (
                      <span className="badge badge-primary" style={{ marginLeft: 6 }}>
                        Bi-set {se.supersetGroupId}
                      </span>
                    )}
                  </div>
                  <div className="tiny muted">Descanso {se.restSec}s</div>
                </div>
                {catalogEx && (
                  <button
                    type="button"
                    className="btn btn-tonal btn-sm"
                    aria-label={`Abrir 3D de ${catalogEx.name}`}
                    onClick={() => setViewerExercise(catalogEx)}
                  >
                    <Box size={16} />
                    <span>3D</span>
                  </button>
                )}
              </div>

              <div className="stack-sm">
                {sets.map((st, idx) => {
                  const meta = SET_TYPE_META[st.setType];
                  const badgeClass =
                    st.setType === 'warmup'
                      ? 'badge-warmup'
                      : st.setType === 'dropset'
                        ? 'badge-dropset'
                        : st.setType === 'failure'
                          ? 'badge-failure'
                          : '';
                  return (
                    <div
                      key={st.id}
                      style={{
                        display: 'grid',
                        gridTemplateColumns: showRpe ? '44px 1fr 1fr 56px 44px' : '44px 1fr 1fr 44px',
                        gap: 6,
                        alignItems: 'center',
                        opacity: st.isCompleted ? 0.92 : 1,
                      }}
                    >
                      <button
                        type="button"
                        className={`badge ${badgeClass}`}
                        style={{ minHeight: 44, justifyContent: 'center', width: '100%' }}
                        title={`Série ${idx + 1} (${meta.labelPtBr}) — toque para alternar`}
                        onClick={() => void onUpdateSet(st.id, { setType: nextSetType(st.setType) })}
                      >
                        {st.setType === 'working' ? idx + 1 : meta.shortCode}
                      </button>

                      {isDuration ? (
                        <>
                          <input
                            className="input"
                            type="number"
                            inputMode="numeric"
                            placeholder="Seg"
                            aria-label={`Duração em segundos série ${idx + 1}`}
                            value={st.durationSec ?? ''}
                            onChange={(e) =>
                              void onUpdateSet(st.id, {
                                durationSec: e.target.value === '' ? null : Number(e.target.value),
                              })
                            }
                            style={{ padding: '8px 6px', textAlign: 'center' }}
                          />
                          <input
                            className="input"
                            type="number"
                            inputMode="decimal"
                            step="0.1"
                            placeholder="km"
                            aria-label={`Distância em km série ${idx + 1}`}
                            value={st.distanceKm ?? ''}
                            onChange={(e) =>
                              void onUpdateSet(st.id, {
                                distanceKm: e.target.value === '' ? null : Number(e.target.value),
                              })
                            }
                            style={{ padding: '8px 6px', textAlign: 'center' }}
                          />
                        </>
                      ) : (
                        <>
                          <input
                            className="input"
                            type="number"
                            inputMode="decimal"
                            step="0.5"
                            placeholder="kg"
                            aria-label={`Carga kg série ${idx + 1}`}
                            value={st.weightKg ?? ''}
                            onChange={(e) =>
                              void onUpdateSet(st.id, {
                                weightKg: e.target.value === '' ? null : Number(e.target.value),
                              })
                            }
                            style={{ padding: '8px 6px', textAlign: 'center' }}
                          />
                          <input
                            className="input"
                            type="number"
                            inputMode="numeric"
                            placeholder="reps"
                            aria-label={`Repetições série ${idx + 1}`}
                            value={st.reps ?? ''}
                            onChange={(e) =>
                              void onUpdateSet(st.id, {
                                reps: e.target.value === '' ? null : Number(e.target.value),
                              })
                            }
                            style={{ padding: '8px 6px', textAlign: 'center' }}
                          />
                        </>
                      )}

                      {showRpe && (
                        <input
                          className="input"
                          type="number"
                          inputMode="decimal"
                          step="0.5"
                          placeholder="RPE"
                          aria-label={`RPE série ${idx + 1}`}
                          value={st.effortValue ?? ''}
                          onChange={(e) =>
                            void onUpdateSet(st.id, {
                              effortType: 'rpe',
                              effortValue: e.target.value === '' ? null : Number(e.target.value),
                            })
                          }
                          style={{ padding: '8px 4px', textAlign: 'center' }}
                        />
                      )}

                      <button
                        type="button"
                        className={`btn ${st.isCompleted ? 'btn-primary' : 'btn-outline'}`}
                        style={{ minWidth: 44, minHeight: 44, padding: 0 }}
                        aria-label={st.isCompleted ? 'Desmarcar série concluída' : 'Marcar série concluída'}
                        onClick={() => {
                          const nextDone = !st.isCompleted;
                          void onUpdateSet(
                            st.id,
                            {
                              isCompleted: nextDone,
                              completedAtEpochMs: nextDone ? Date.now() : null,
                            },
                            nextDone ? se : undefined,
                          );
                        }}
                      >
                        <Check size={18} />
                      </button>
                    </div>
                  );
                })}
              </div>

              <div className="row-between">
                <button type="button" className="btn btn-tonal btn-sm" onClick={() => void onAddSet(se.id)}>
                  <Plus size={16} />
                  <span>Adicionar série</span>
                </button>
                {sets.length > 0 && (
                  <button
                    type="button"
                    className="btn btn-outline btn-sm"
                    onClick={() => void onDeleteSet(sets[sets.length - 1].id)}
                  >
                    Remover última
                  </button>
                )}
              </div>
            </div>
          );
        })}

        <button type="button" className="btn btn-tonal btn-full" onClick={() => setPickerOpen(true)}>
          <Plus size={18} />
          <span>Adicionar exercício</span>
        </button>
      </div>

      <RestTimerBar
        timer={timer}
        soundEnabled={restSoundEnabled}
        onAdjust={onAdjustTimer}
        onSkip={onSkipTimer}
      />

      {pickerOpen && (
        <div className="modal-backdrop" role="dialog" aria-modal="true" aria-label="Adicionar exercício ao treino">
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
                  onClick={() => {
                    void onAddExercise(ex);
                    setPickerOpen(false);
                    setPickerQuery('');
                  }}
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

      {viewerExercise && (
        <ExerciseDetailModal
          exercise={viewerExercise}
          onClose={() => setViewerExercise(null)}
          onSaveNotes={onSaveExerciseNotes}
        />
      )}

      {showFinish && (
        <FinishWorkoutModal
          session={session}
          sets={sessionSets}
          socialClient={socialClient}
          onCancel={() => setShowFinish(false)}
          onConfirmFinish={async (payload) => {
            await onFinish(payload);
            setShowFinish(false);
          }}
        />
      )}
    </div>
  );
}
