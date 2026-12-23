import { Calendar, ChevronDown, ChevronRight, ChevronUp, Trash2, Trophy } from 'lucide-react';
import { useMemo, useState } from 'react';
import {
  computePersonalRecords,
  computeSessionVolumeKg,
  formatDurationHuman,
} from '../../domain/calculators';
import {
  type SessionExerciseRecord,
  type SessionSetRecord,
  WORKOUT_CATEGORY_LABELS,
  type WorkoutSessionRecord,
} from '../../domain/models';
import { computeExerciseProgressSeries, computeWeeklyMuscleVolume } from '../../domain/qolCalculators';
import { MUSCLE_GROUP_LABELS } from '../../domain/models';
import { ExerciseProgressModal } from './ExerciseProgressModal';

interface SessionHistoryViewProps {
  sessions: WorkoutSessionRecord[];
  sessionExercises: SessionExerciseRecord[];
  sessionSets: SessionSetRecord[];
  onDeleteSession: (sessionId: string) => Promise<void>;
}

export function SessionHistoryView({
  sessions,
  sessionExercises,
  sessionSets,
  onDeleteSession,
}: SessionHistoryViewProps) {
  const [expandedId, setExpandedId] = useState<string | null>(null);
  const [selectedPr, setSelectedPr] = useState<{ key: string; name: string } | null>(null);

  const finishedSessions = useMemo(
    () =>
      sessions
        .filter((s) => s.finishedAtEpochMs !== null)
        .sort((a, b) => (b.finishedAtEpochMs ?? 0) - (a.finishedAtEpochMs ?? 0)),
    [sessions],
  );

  const exercisesBySession = useMemo(() => {
    const map = new Map<string, SessionExerciseRecord[]>();
    for (const se of sessionExercises) {
      const list = map.get(se.sessionId) ?? [];
      list.push(se);
      map.set(se.sessionId, list);
    }
    for (const list of map.values()) list.sort((a, b) => a.orderIndex - b.orderIndex);
    return map;
  }, [sessionExercises]);

  const setsByEx = useMemo(() => {
    const map = new Map<string, SessionSetRecord[]>();
    for (const st of sessionSets) {
      const list = map.get(st.sessionExerciseId) ?? [];
      list.push(st);
      map.set(st.sessionExerciseId, list);
    }
    for (const list of map.values()) list.sort((a, b) => a.orderIndex - b.orderIndex);
    return map;
  }, [sessionSets]);

  const prs = useMemo(
    () => computePersonalRecords(sessionExercises, sessionSets).slice(0, 12),
    [sessionExercises, sessionSets],
  );
  const weeklyMuscles = useMemo(
    () => computeWeeklyMuscleVolume(sessions, sessionExercises, sessionSets),
    [sessions, sessionExercises, sessionSets],
  );
  const maxMuscleSets = Math.max(1, ...weeklyMuscles.map((m) => m.completedWorkingSets));
  const selectedPrPoints = useMemo(
    () =>
      selectedPr
        ? computeExerciseProgressSeries(sessions, sessionExercises, sessionSets, selectedPr.key)
        : [],
    [selectedPr, sessions, sessionExercises, sessionSets],
  );

  return (
    <div className="stack-md">
      <div className="card stack-sm">
        <h3 className="section-title">Músculos na semana (últimos 7 dias)</h3>
        {weeklyMuscles.length === 0 ? (
          <p className="small muted" style={{ margin: 0 }}>
            Conclua treinos para acompanhar as séries válidas por grupo muscular.
          </p>
        ) : (
          <div className="stack-sm">
            {weeklyMuscles.map((item) => (
              <div key={item.muscle} className="stack-sm" style={{ gap: 3 }}>
                <div className="row-between tiny">
                  <span style={{ fontWeight: 700 }}>{MUSCLE_GROUP_LABELS[item.muscle]}</span>
                  <span className="muted">{item.completedWorkingSets} série(s)</span>
                </div>
                <div style={{ height: 8, borderRadius: 999, background: 'var(--surface-highest)', overflow: 'hidden' }}>
                  <div
                    style={{
                      height: '100%',
                      width: `${Math.round((item.completedWorkingSets / maxMuscleSets) * 100)}%`,
                      background: 'var(--primary)',
                    }}
                  />
                </div>
              </div>
            ))}
          </div>
        )}
      </div>

      <div className="card stack-sm">
        <div className="row">
          <Trophy size={18} color="var(--dropset)" />
          <h3 className="section-title">Recordes pessoais (1RM estimado)</h3>
        </div>
        {prs.length === 0 ? (
          <p className="small muted" style={{ margin: 0 }}>
            Conclua treinos com carga e repetições para calcular seus PRs automaticamente.
          </p>
        ) : (
          <div className="stack-sm">
            {prs.map((pr) => (
              <button
                key={pr.exerciseKey}
                type="button"
                className="row-between"
                style={{ width: '100%', textAlign: 'left', padding: '8px 0', borderBottom: '1px solid var(--border)' }}
                onClick={() => setSelectedPr({ key: pr.exerciseKey, name: pr.exerciseName })}
              >
                <div style={{ minWidth: 0, flex: 1 }}>
                  <div style={{ fontWeight: 700, fontSize: 14, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
                    {pr.exerciseName}
                  </div>
                  <div className="tiny muted">
                    Melhor série: {pr.bestWeightKg} kg × {pr.bestReps} reps
                  </div>
                </div>
                <div className="row" style={{ gap: 4 }}>
                  <span className="badge badge-primary">{pr.estimated1RmKg} kg</span>
                  <ChevronRight size={16} color="var(--text-secondary)" />
                </div>
              </button>
            ))}
          </div>
        )}
      </div>

      <div className="row">
        <Calendar size={18} color="var(--primary)" />
        <h3 className="section-title">Histórico de treinos ({finishedSessions.length})</h3>
      </div>

      {finishedSessions.length === 0 ? (
        <div className="card empty-state">
          <p style={{ margin: 0 }}>Nenhum treino concluído ainda.</p>
        </div>
      ) : (
        <div className="stack-sm">
          {finishedSessions.map((s) => {
            const exs = exercisesBySession.get(s.id) ?? [];
            const allSets = exs.flatMap((e) => setsByEx.get(e.id) ?? []);
            const vol = computeSessionVolumeKg(allSets);
            const completed = allSets.filter((st) => st.isCompleted).length;
            const expanded = expandedId === s.id;
            return (
              <div key={s.id} className="card stack-sm">
                <button
                  type="button"
                  className="row-between"
                  style={{ textAlign: 'left', width: '100%' }}
                  onClick={() => setExpandedId(expanded ? null : s.id)}
                >
                  <div style={{ minWidth: 0, flex: 1 }}>
                    <div style={{ fontWeight: 800, fontSize: 15 }}>{s.title}</div>
                    <div className="tiny muted">
                      {new Date(s.startedAtEpochMs).toLocaleDateString('pt-BR')} ·{' '}
                      {WORKOUT_CATEGORY_LABELS[s.category]} · {formatDurationHuman(s.durationSec)}
                    </div>
                    <div className="row-wrap" style={{ marginTop: 4 }}>
                      <span className="badge">{completed} séries</span>
                      <span className="badge badge-primary">{vol.toLocaleString('pt-BR')} kg</span>
                    </div>
                  </div>
                  {expanded ? <ChevronUp size={18} /> : <ChevronDown size={18} />}
                </button>

                {expanded && (
                  <div className="stack-sm" style={{ paddingTop: 6, borderTop: '1px solid var(--border)' }}>
                    {exs.map((ex) => {
                      const stList = (setsByEx.get(ex.id) ?? []).filter((x) => x.isCompleted);
                      return (
                        <div key={ex.id} className="stack-sm" style={{ gap: 2 }}>
                          <div style={{ fontWeight: 700, fontSize: 13 }}>{ex.exerciseNameSnapshot}</div>
                          <div className="tiny muted">
                            {stList.length === 0
                              ? 'Sem séries concluídas'
                              : stList
                                  .map((st) =>
                                    st.durationSec
                                      ? `${st.durationSec}s`
                                      : `${st.weightKg ?? 0}kg×${st.reps ?? 0}`,
                                  )
                                  .join(' · ')}
                          </div>
                        </div>
                      );
                    })}
                    {s.notes && <div className="tiny muted">Obs.: {s.notes}</div>}
                    <button
                      type="button"
                      className="btn btn-outline btn-sm"
                      onClick={() => {
                        if (window.confirm(`Excluir o treino "${s.title}"?`)) {
                          void onDeleteSession(s.id);
                        }
                      }}
                    >
                      <Trash2 size={15} color="var(--failure)" />
                      <span>Excluir treino</span>
                    </button>
                  </div>
                )}
              </div>
            );
          })}
        </div>
      )}

      {selectedPr && (
        <ExerciseProgressModal
          exerciseName={selectedPr.name}
          points={selectedPrPoints}
          onClose={() => setSelectedPr(null)}
        />
      )}
    </div>
  );
}
