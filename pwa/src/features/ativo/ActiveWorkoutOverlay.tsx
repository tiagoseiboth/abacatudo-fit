import {
  ArrowLeftRight,
  Box,
  Calculator,
  Check,
  ChevronDown,
  Copy,
  Flame,
  Link2,
  Minus,
  Play,
  Plus,
  Square,
  Star,
  Timer,
  Trash2,
  Trophy,
  X,
} from 'lucide-react';
import { useEffect, useMemo, useState } from 'react';
import type { SupabaseSocialClient } from '../../data/remote/supabaseSocialClient';
import { computeSessionVolumeKg, formatDurationMmSs, normalizeSearchText } from '../../domain/calculators';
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
import {
  computeLastReference,
  computeProgressionSuggestion,
  detectLivePr,
  formatWeightKg,
} from '../../domain/qolCalculators';
import type { RestTimerSnapshot } from '../../domain/restTimer';
import { unlockRestAudio } from '../../domain/webAudioAlert';
import { ExerciseDetailModal } from '../exercicios/ExerciseDetailModal';
import { FinishWorkoutModal, type FinishWorkoutPayload } from './FinishWorkoutModal';
import { PlateCalculatorModal } from './PlateCalculatorModal';
import { RestTimerBar } from './RestTimerBar';
import { SwapExerciseModal } from './SwapExerciseModal';

interface ActiveWorkoutOverlayProps {
  session: WorkoutSessionRecord;
  sessionExercises: SessionExerciseRecord[];
  sessionSets: SessionSetRecord[];
  allSessions: WorkoutSessionRecord[];
  allSessionExercises: SessionExerciseRecord[];
  allSessionSets: SessionSetRecord[];
  exercises: ExerciseRecord[];
  showRpeDefault: boolean;
  restSoundEnabled: boolean;
  quickWeightStepKg: number;
  hasSourceTemplateChanges: boolean;
  timer: RestTimerSnapshot;
  socialClient: SupabaseSocialClient;
  onMinimize: () => void;
  onDiscard: () => Promise<void>;
  onAddExercise: (ex: ExerciseRecord) => Promise<void>;
  onSwapExercise: (sessionExerciseId: string, nextEx: ExerciseRecord, keepLoads: boolean) => Promise<void>;
  onAddWarmupSets: (sessionExerciseId: string, workingWeightKg: number) => Promise<void>;
  onToggleSuperset: (sessionExerciseId: string, prevExerciseId: string | null) => Promise<void>;
  onUpdateExerciseRest: (sessionExerciseId: string, restSec: number) => Promise<void>;
  onCopyWeightToNext: (sessionExerciseId: string, setId: string, weightKg: number) => Promise<void>;
  onAddSet: (sessionExerciseId: string) => Promise<void>;
  onUpdateSet: (setId: string, patch: Partial<SessionSetRecord>, triggerTimerForEx?: SessionExerciseRecord) => Promise<void>;
  onDeleteSet: (setId: string) => Promise<void>;
  onDeleteExercise: (sessionExerciseId: string) => Promise<void>;
  onSaveExerciseNotes: (exerciseId: string, notes: string) => Promise<void>;
  onToggleFavorite: (exerciseId: string) => Promise<void>;
  onAdjustTimer: (deltaSec: number) => void;
  onSkipTimer: () => void;
  onFinish: (payload: FinishWorkoutPayload) => Promise<void>;
  onToast: (msg: string) => void;
}

const REST_PRESETS = [30, 60, 90, 120, 150, 180];

function nextSetType(current: SetType): SetType {
  const idx = SET_TYPES.indexOf(current);
  return SET_TYPES[(idx + 1) % SET_TYPES.length];
}

export function ActiveWorkoutOverlay(props: ActiveWorkoutOverlayProps) {
  const {
    session,
    sessionExercises,
    sessionSets,
    allSessions,
    allSessionExercises,
    allSessionSets,
    exercises,
    showRpeDefault,
    restSoundEnabled,
    quickWeightStepKg,
    hasSourceTemplateChanges,
    timer,
    socialClient,
  } = props;

  const [elapsedSec, setElapsedSec] = useState(() =>
    Math.max(0, Math.floor((Date.now() - session.startedAtEpochMs) / 1000)),
  );
  const [showRpe, setShowRpe] = useState(showRpeDefault);
  const [pickerOpen, setPickerOpen] = useState(false);
  const [pickerQuery, setPickerQuery] = useState('');
  const [pickerFavOnly, setPickerFavOnly] = useState(false);
  const [viewerExercise, setViewerExercise] = useState<ExerciseRecord | null>(null);
  const [plateCalcWeight, setPlateCalcWeight] = useState<number | null>(null);
  const [swapTarget, setSwapTarget] = useState<{ seId: string; ex: ExerciseRecord } | null>(null);
  const [restPickerExId, setRestPickerExId] = useState<string | null>(null);
  const [livePrSetIds, setLivePrSetIds] = useState<Set<string>>(() => new Set());
  const [stopwatch, setStopwatch] = useState<{ setId: string; startedAtMs: number; elapsed: number } | null>(null);
  const [showFinish, setShowFinish] = useState(false);

  useEffect(() => {
    const id = window.setInterval(() => {
      setElapsedSec(Math.max(0, Math.floor((Date.now() - session.startedAtEpochMs) / 1000)));
    }, 1000);
    return () => window.clearInterval(id);
  }, [session.startedAtEpochMs]);

  useEffect(() => {
    if (!stopwatch) return;
    const id = window.setInterval(() => {
      setStopwatch((prev) =>
        prev ? { ...prev, elapsed: Math.max(0, Math.floor((Date.now() - prev.startedAtMs) / 1000)) } : null,
      );
    }, 250);
    return () => window.clearInterval(id);
  }, [stopwatch?.setId, stopwatch?.startedAtMs]);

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

  const totalSetsCount = sessionSets.length;
  const completedSetsCount = sessionSets.filter((s) => s.isCompleted).length;
  const progressPct = totalSetsCount > 0 ? Math.round((completedSetsCount / totalSetsCount) * 100) : 0;
  const liveVolumeKg = computeSessionVolumeKg(sessionSets);

  const pickerResults = useMemo(() => {
    const norm = normalizeSearchText(pickerQuery);
    return exercises
      .filter((e) => !e.isArchived)
      .filter((e) => (pickerFavOnly ? e.isFavorite : true))
      .filter((e) => {
        if (!norm) return true;
        return (
          normalizeSearchText(e.name).includes(norm) ||
          normalizeSearchText(MUSCLE_GROUP_LABELS[e.primaryMuscle]).includes(norm)
        );
      })
      .sort((a, b) => {
        if (a.isFavorite !== b.isFavorite) return a.isFavorite ? -1 : 1;
        return a.name.localeCompare(b.name, 'pt-BR');
      });
  }, [exercises, pickerQuery, pickerFavOnly]);

  const handleToggleComplete = async (se: SessionExerciseRecord, st: SessionSetRecord) => {
    const nextDone = !st.isCompleted;
    await props.onUpdateSet(
      st.id,
      {
        isCompleted: nextDone,
        completedAtEpochMs: nextDone ? Date.now() : null,
      },
      nextDone ? se : undefined,
    );

    if (nextDone) {
      const pr = detectLivePr(allSessions, allSessionExercises, allSessionSets, {
        exerciseId: se.exerciseId,
        weightKg: st.weightKg,
        reps: st.reps,
        setType: st.setType,
        excludeSetId: st.id,
      });
      if (pr.isAnyPr) {
        setLivePrSetIds((prev) => new Set(prev).add(st.id));
        props.onToast(`🏆 ${pr.labelPtBr} (${se.exerciseNameSnapshot})`);
      }
    } else {
      setLivePrSetIds((prev) => {
        const next = new Set(prev);
        next.delete(st.id);
        return next;
      });
    }
  };

  return (
    <div
      className="modal-sheet modal-fullscreen"
      style={{ position: 'fixed', inset: 0, zIndex: 55, maxWidth: 'none' }}
      onPointerDown={() => unlockRestAudio()}
    >
      <div className="modal-header">
        <button type="button" className="icon-btn" onClick={props.onMinimize} aria-label="Minimizar treino">
          <ChevronDown size={22} />
        </button>
        <div style={{ flex: 1, minWidth: 0, textAlign: 'center' }}>
          <div style={{ fontWeight: 800, fontSize: 15, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
            {session.title}
          </div>
          <div className="tiny muted" style={{ fontVariantNumeric: 'tabular-nums' }}>
            {formatDurationMmSs(elapsedSec)} · {completedSetsCount}/{totalSetsCount} séries
          </div>
        </div>
        <button type="button" className="btn btn-primary btn-sm" onClick={() => setShowFinish(true)}>
          Concluir
        </button>
      </div>

      {/* Barra de progresso + volume total ao vivo */}
      <div style={{ padding: '8px 14px', background: 'var(--surface)', borderBottom: '1px solid var(--border)' }}>
        <div className="row-between tiny" style={{ marginBottom: 4 }}>
          <span className="muted">
            {completedSetsCount}/{totalSetsCount} séries concluídas ({progressPct}%)
          </span>
          <strong style={{ color: 'var(--primary)' }}>Volume: {liveVolumeKg.toLocaleString('pt-BR')} kg</strong>
        </div>
        <div style={{ height: 5, borderRadius: 999, background: 'var(--surface-highest)', overflow: 'hidden' }}>
          <div
            style={{
              height: '100%',
              width: `${progressPct}%`,
              background: 'var(--primary)',
              transition: 'width 0.2s ease',
            }}
          />
        </div>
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
                void props.onDiscard();
              }
            }}
          >
            <Trash2 size={15} color="var(--failure)" />
            <span>Descartar</span>
          </button>
        </div>

        {sortedExercises.map((se, exIdx) => {
          const catalogEx = se.exerciseId ? exercisesById.get(se.exerciseId) : undefined;
          const sets = setsByEx.get(se.id) ?? [];
          const isDuration = se.trackingTypeSnapshot === 'duration_only' || se.trackingTypeSnapshot === 'duration_distance';
          const lastRef = se.exerciseId
            ? computeLastReference(allSessions, allSessionExercises, allSessionSets, se.exerciseId)
            : null;
          const suggestion = se.exerciseId
            ? computeProgressionSuggestion(allSessions, allSessionExercises, allSessionSets, se.exerciseId, se.trackingTypeSnapshot)
            : null;
          const firstWorkWeight =
            sets.find((s) => s.setType !== 'warmup' && (s.weightKg ?? 0) > 0)?.weightKg ??
            lastRef?.weightKg ??
            0;
          const prevSe = exIdx > 0 ? sortedExercises[exIdx - 1] : null;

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
              <div className="row-between" style={{ alignItems: 'flex-start' }}>
                <div style={{ minWidth: 0, flex: 1 }}>
                  <div style={{ fontWeight: 800, fontSize: 15 }}>
                    {exIdx + 1}. {se.exerciseNameSnapshot}
                    {se.supersetGroupId && (
                      <span className="badge badge-primary" style={{ marginLeft: 6 }}>
                        Bi-set
                      </span>
                    )}
                  </div>
                  <div className="row-wrap" style={{ marginTop: 4, gap: 4 }}>
                    <button
                      type="button"
                      className="badge"
                      onClick={() => setRestPickerExId(restPickerExId === se.id ? null : se.id)}
                      aria-label={`Alterar descanso de ${se.exerciseNameSnapshot}`}
                    >
                      <Timer size={12} /> {se.restSec}s
                    </button>
                    {lastRef && (
                      <span className="badge badge-primary">Última: {lastRef.setSummary}</span>
                    )}
                  </div>
                </div>
                <div className="row" style={{ gap: 2 }}>
                  {catalogEx && (
                    <button
                      type="button"
                      className="icon-btn"
                      aria-label={`Abrir 3D de ${catalogEx.name}`}
                      onClick={() => setViewerExercise(catalogEx)}
                    >
                      <Box size={18} color="var(--primary)" />
                    </button>
                  )}
                  <button
                    type="button"
                    className="icon-btn"
                    aria-label={`Remover ${se.exerciseNameSnapshot}`}
                    onClick={() => void props.onDeleteExercise(se.id)}
                  >
                    <Trash2 size={16} color="var(--failure)" />
                  </button>
                </div>
              </div>

              {restPickerExId === se.id && (
                <div className="chip-strip">
                  {REST_PRESETS.map((sec) => (
                    <button
                      key={sec}
                      type="button"
                      className={`chip${se.restSec === sec ? ' active' : ''}`}
                      onClick={() => {
                        void props.onUpdateExerciseRest(se.id, sec);
                        setRestPickerExId(null);
                      }}
                    >
                      {sec}s
                    </button>
                  ))}
                </div>
              )}

              {suggestion && (
                <div className="alert-box row-between" style={{ padding: '6px 10px' }}>
                  <div style={{ minWidth: 0 }}>
                    <div style={{ fontWeight: 700, fontSize: 13 }}>{suggestion.labelPtBr}</div>
                    <div className="tiny muted">{suggestion.reasonPtBr}</div>
                  </div>
                  <button
                    type="button"
                    className="btn btn-tonal btn-sm"
                    onClick={() => {
                      const targetSet = sets.find((s) => !s.isCompleted && s.setType === 'working') ?? sets[0];
                      if (!targetSet) return;
                      void props.onUpdateSet(targetSet.id, {
                        weightKg: suggestion.suggestedWeightKg ?? targetSet.weightKg,
                        reps: suggestion.suggestedReps ?? targetSet.reps,
                      });
                    }}
                  >
                    Aplicar
                  </button>
                </div>
              )}

              <div className="chip-strip">
                {catalogEx && (
                  <button
                    type="button"
                    className="chip"
                    onClick={() => setSwapTarget({ seId: se.id, ex: catalogEx })}
                  >
                    <ArrowLeftRight size={14} /> Trocar
                  </button>
                )}
                {!isDuration && (
                  <button
                    type="button"
                    className="chip"
                    onClick={() => void props.onAddWarmupSets(se.id, firstWorkWeight)}
                  >
                    <Flame size={14} /> + Aquecimento
                  </button>
                )}
                {!isDuration && (
                  <button
                    type="button"
                    className="chip"
                    onClick={() => setPlateCalcWeight(firstWorkWeight || 60)}
                  >
                    <Calculator size={14} /> Anilhas
                  </button>
                )}
                {prevSe && (
                  <button
                    type="button"
                    className={`chip${se.supersetGroupId ? ' active' : ''}`}
                    onClick={() => void props.onToggleSuperset(se.id, prevSe.id)}
                  >
                    <Link2 size={14} /> {se.supersetGroupId ? 'Remover Bi-set' : '+ Bi-set'}
                  </button>
                )}
              </div>

              <div className="stack-sm">
                {sets.map((st, idx) => {
                  const meta = SET_TYPE_META[st.setType];
                  const isPr = livePrSetIds.has(st.id);
                  const isSwRunning = stopwatch?.setId === st.id;
                  const badgeClass =
                    st.setType === 'warmup'
                      ? 'badge-warmup'
                      : st.setType === 'dropset'
                        ? 'badge-dropset'
                        : st.setType === 'failure'
                          ? 'badge-failure'
                          : '';

                  return (
                    <div key={st.id} className="stack-sm" style={{ gap: 4 }}>
                      <div
                        style={{
                          display: 'grid',
                          gridTemplateColumns: showRpe ? '44px 1fr 1fr 56px 44px' : '44px 1fr 1fr 44px',
                          gap: 6,
                          alignItems: 'center',
                        }}
                      >
                        <button
                          type="button"
                          className={`badge ${badgeClass}`}
                          style={{ minHeight: 44, justifyContent: 'center', width: '100%' }}
                          title={`Série ${idx + 1} (${meta.labelPtBr})`}
                          onClick={() => void props.onUpdateSet(st.id, { setType: nextSetType(st.setType) })}
                        >
                          {st.setType === 'working' ? idx + 1 : meta.shortCode}
                        </button>

                        {isDuration ? (
                          <>
                            <div className="row" style={{ gap: 2 }}>
                              <input
                                className="input"
                                type="number"
                                inputMode="numeric"
                                placeholder="Seg"
                                aria-label={`Duração em segundos série ${idx + 1}`}
                                value={isSwRunning ? stopwatch.elapsed : st.durationSec ?? ''}
                                onChange={(e) =>
                                  void props.onUpdateSet(st.id, {
                                    durationSec: e.target.value === '' ? null : Number(e.target.value),
                                  })
                                }
                                style={{ padding: '8px 4px', textAlign: 'center' }}
                              />
                              <button
                                type="button"
                                className="icon-btn"
                                style={{ minWidth: 36, padding: 0 }}
                                aria-label={isSwRunning ? 'Parar cronômetro' : 'Iniciar cronômetro'}
                                onClick={() => {
                                  if (isSwRunning) {
                                    void props.onUpdateSet(st.id, { durationSec: Math.max(1, stopwatch.elapsed) });
                                    setStopwatch(null);
                                  } else {
                                    setStopwatch({ setId: st.id, startedAtMs: Date.now(), elapsed: 0 });
                                  }
                                }}
                              >
                                {isSwRunning ? <Square size={14} color="var(--failure)" /> : <Play size={14} color="var(--primary)" />}
                              </button>
                            </div>
                            <input
                              className="input"
                              type="number"
                              inputMode="decimal"
                              step="0.1"
                              placeholder="km"
                              aria-label={`Distância em km série ${idx + 1}`}
                              value={st.distanceKm ?? ''}
                              onChange={(e) =>
                                void props.onUpdateSet(st.id, {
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
                                void props.onUpdateSet(st.id, {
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
                                void props.onUpdateSet(st.id, {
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
                              void props.onUpdateSet(st.id, {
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
                          onClick={() => void handleToggleComplete(se, st)}
                        >
                          <Check size={18} />
                        </button>
                      </div>

                      <div className="row-between" style={{ paddingLeft: 50, minHeight: 28 }}>
                        {!isDuration ? (
                          <div className="row" style={{ gap: 4 }}>
                            <button
                              type="button"
                              className="badge"
                              aria-label={`Reduzir ${formatWeightKg(quickWeightStepKg)}`}
                              onClick={() =>
                                void props.onUpdateSet(st.id, {
                                  weightKg: Math.max(0, (st.weightKg ?? 0) - quickWeightStepKg),
                                })
                              }
                            >
                              <Minus size={11} /> {quickWeightStepKg}
                            </button>
                            <button
                              type="button"
                              className="badge"
                              aria-label={`Aumentar ${formatWeightKg(quickWeightStepKg)}`}
                              onClick={() =>
                                void props.onUpdateSet(st.id, {
                                  weightKg: Math.max(0, (st.weightKg ?? 0) + quickWeightStepKg),
                                })
                              }
                            >
                              <Plus size={11} /> {quickWeightStepKg}
                            </button>
                            {idx < sets.length - 1 && (st.weightKg ?? 0) > 0 && (
                              <button
                                type="button"
                                className="badge"
                                title="Copiar carga para próximas séries"
                                onClick={() => void props.onCopyWeightToNext(se.id, st.id, st.weightKg!)}
                              >
                                <Copy size={11} /> Copiar
                              </button>
                            )}
                          </div>
                        ) : (
                          <span />
                        )}
                        {isPr && (
                          <span className="badge badge-dropset" style={{ fontWeight: 900 }}>
                            <Trophy size={11} /> PR!
                          </span>
                        )}
                      </div>
                    </div>
                  );
                })}
              </div>

              <div className="row-between">
                <button type="button" className="btn btn-tonal btn-sm" onClick={() => void props.onAddSet(se.id)}>
                  <Plus size={16} />
                  <span>Adicionar série</span>
                </button>
                {sets.length > 0 && (
                  <button
                    type="button"
                    className="btn btn-outline btn-sm"
                    onClick={() => void props.onDeleteSet(sets[sets.length - 1].id)}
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
        onAdjust={props.onAdjustTimer}
        onSkip={props.onSkipTimer}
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
              <button
                type="button"
                className={`chip${pickerFavOnly ? ' active' : ''}`}
                style={{ alignSelf: 'flex-start' }}
                onClick={() => setPickerFavOnly((v) => !v)}
              >
                <Star size={14} /> Favoritos
              </button>
              {pickerResults.map((ex) => (
                <button
                  key={ex.id}
                  type="button"
                  className="card row-between"
                  style={{ textAlign: 'left', width: '100%' }}
                  onClick={() => {
                    void props.onAddExercise(ex);
                    setPickerOpen(false);
                    setPickerQuery('');
                  }}
                >
                  <div>
                    <div style={{ fontWeight: 700, display: 'flex', alignItems: 'center', gap: 6 }}>
                      {ex.isFavorite && <Star size={14} fill="var(--dropset)" color="var(--dropset)" />}
                      <span>{ex.name}</span>
                    </div>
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
          exercise={exercisesById.get(viewerExercise.id) ?? viewerExercise}
          onClose={() => setViewerExercise(null)}
          onSaveNotes={props.onSaveExerciseNotes}
          onToggleFavorite={props.onToggleFavorite}
        />
      )}

      {plateCalcWeight !== null && (
        <PlateCalculatorModal initialTargetKg={plateCalcWeight} onClose={() => setPlateCalcWeight(null)} />
      )}

      {swapTarget && (
        <SwapExerciseModal
          currentExercise={swapTarget.ex}
          allExercises={exercises}
          onClose={() => setSwapTarget(null)}
          onConfirmSwap={(nextEx, keepLoads) => props.onSwapExercise(swapTarget.seId, nextEx, keepLoads)}
        />
      )}

      {showFinish && (
        <FinishWorkoutModal
          session={session}
          sets={sessionSets}
          socialClient={socialClient}
          hasSourceTemplateChanges={hasSourceTemplateChanges}
          onCancel={() => setShowFinish(false)}
          onConfirmFinish={async (payload) => {
            await props.onFinish(payload);
            setShowFinish(false);
          }}
        />
      )}
    </div>
  );
}
