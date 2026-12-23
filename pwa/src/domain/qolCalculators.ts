import {
  computeSessionVolumeKg,
  estimateOneRepMaxKg,
  formatDurationMmSs,
  todayLocalDateIso,
} from './calculators';
import type {
  ExerciseRecord,
  MuscleGroup,
  SessionExerciseRecord,
  SessionSetRecord,
  TrackingType,
  WorkoutSessionRecord,
  WorkoutTemplateRecord,
} from './models';

export const STANDARD_PLATES_KG: number[] = [25, 20, 15, 10, 5, 2.5, 2, 1.25, 1];

export interface BarbellPlateBreakdown {
  targetWeightKg: number;
  barWeightKg: number;
  achievedWeightKg: number;
  perSidePlatesKg: number[];
  remainderKg: number;
}

export interface ExerciseLastReference {
  setSummary: string;
  weightKg: number | null;
  reps: number | null;
  durationSec: number | null;
  distanceKm: number | null;
}

export interface ProgressionSuggestion {
  suggestedWeightKg: number | null;
  suggestedReps: number | null;
  labelPtBr: string;
  reasonPtBr: string;
}

export interface WarmupSetTarget {
  weightKg: number;
  reps: number;
  label: string;
}

export interface LivePrCheckResult {
  isWeightPr: boolean;
  is1RmPr: boolean;
  isAnyPr: boolean;
  labelPtBr: string;
}

export interface ExerciseProgressPoint {
  sessionId: string;
  dateEpochMs: number;
  dateLabel: string;
  maxWeightKg: number;
  estimated1RmKg: number;
  totalVolumeKg: number;
  bestSetSummary: string;
}

export interface WeeklyRoutineSummary {
  workoutsThisWeek: number;
  weeklyGoal: number;
  currentWeekStreak: number;
  bestWeekStreak: number;
  trainedWeekdays: boolean[]; // [Seg, Ter, Qua, Qui, Sex, Sáb, Dom]
  suggestedNextTemplate: WorkoutTemplateRecord | null;
}

export interface MuscleWeeklyVolume {
  muscle: MuscleGroup;
  completedWorkingSets: number;
}

export function formatWeightKg(weightKg: number): string {
  const rounded = Math.round(weightKg);
  if (Math.abs(weightKg - rounded) < 0.05) return `${rounded} kg`;
  return `${weightKg.toFixed(1).replace('.', ',')} kg`;
}

export function computeBarbellPlates(
  targetWeightKg: number,
  barWeightKg = 20,
  availablePlatesKg: number[] = STANDARD_PLATES_KG,
): BarbellPlateBreakdown {
  const safeBar = Math.max(0, barWeightKg);
  const safeTarget = Math.max(0, targetWeightKg);
  if (safeTarget <= safeBar + 1e-4) {
    return {
      targetWeightKg: safeTarget,
      barWeightKg: safeBar,
      achievedWeightKg: Math.round(safeBar * 100) / 100,
      perSidePlatesKg: [],
      remainderKg: 0,
    };
  }
  const sorted = Array.from(new Set(availablePlatesKg.filter((p) => p > 0))).sort((a, b) => b - a);
  let remainingPerSide = (safeTarget - safeBar) / 2;
  const chosen: number[] = [];
  for (const plate of sorted) {
    while (remainingPerSide + 1e-4 >= plate && chosen.length < 24) {
      chosen.push(plate);
      remainingPerSide -= plate;
    }
  }
  const achieved = Math.round((safeBar + chosen.reduce((a, b) => a + b, 0) * 2) * 100) / 100;
  const rem = Math.round(Math.max(0, safeTarget - achieved) * 100) / 100;
  return {
    targetWeightKg: safeTarget,
    barWeightKg: safeBar,
    achievedWeightKg: achieved,
    perSidePlatesKg: chosen,
    remainderKg: rem,
  };
}

function formatSetShortSummary(set: SessionSetRecord, trackingType: TrackingType): string {
  const parts: string[] = [];
  if (trackingType === 'weight_reps' && set.weightKg !== null) {
    parts.push(formatWeightKg(set.weightKg));
  }
  if (set.reps !== null && set.reps > 0) parts.push(`${set.reps} reps`);
  if (set.durationSec !== null && set.durationSec > 0) parts.push(formatDurationMmSs(set.durationSec));
  if (set.distanceKm !== null && set.distanceKm > 0) parts.push(`${set.distanceKm.toFixed(2).replace('.', ',')} km`);
  return parts.length === 0 ? '—' : parts.join(' × ');
}

function parseRepRange(targetRepsLabel?: string | null): [number, number] {
  const raw = (targetRepsLabel ?? '').trim();
  if (raw) {
    const rangeMatch = raw.match(/(\d+)\s*[-–a]\s*(\d+)/);
    if (rangeMatch) {
      const a = Number.parseInt(rangeMatch[1], 10);
      const b = Number.parseInt(rangeMatch[2], 10);
      if (a > 0 && b >= a) return [a, b];
    }
    const singleMatch = raw.match(/(\d+)/);
    if (singleMatch) {
      const n = Number.parseInt(singleMatch[1], 10);
      if (n > 0) return [Math.max(1, n - 2), n];
    }
  }
  return [8, 10];
}

export function computeLastReference(
  sessions: WorkoutSessionRecord[],
  sessionExercises: SessionExerciseRecord[],
  sessionSets: SessionSetRecord[],
  exerciseId: string,
): ExerciseLastReference | null {
  const finished = sessions
    .filter((s) => s.finishedAtEpochMs !== null)
    .sort((a, b) => (b.finishedAtEpochMs ?? b.startedAtEpochMs) - (a.finishedAtEpochMs ?? a.startedAtEpochMs));

  const exBySession = new Map<string, SessionExerciseRecord[]>();
  for (const se of sessionExercises) {
    const list = exBySession.get(se.sessionId) ?? [];
    list.push(se);
    exBySession.set(se.sessionId, list);
  }
  const setsByEx = new Map<string, SessionSetRecord[]>();
  for (const st of sessionSets) {
    const list = setsByEx.get(st.sessionExerciseId) ?? [];
    list.push(st);
    setsByEx.set(st.sessionExerciseId, list);
  }

  for (const s of finished) {
    const match = (exBySession.get(s.id) ?? []).find((se) => se.exerciseId === exerciseId);
    if (!match) continue;
    const completed = (setsByEx.get(match.id) ?? []).filter((st) => st.isCompleted);
    if (completed.length === 0) continue;
    const best = completed.reduce((acc, cur) => {
      const scoreAcc = (acc.weightKg ?? 0) * 1000 + (acc.reps ?? 0) + (acc.durationSec ?? 0);
      const scoreCur = (cur.weightKg ?? 0) * 1000 + (cur.reps ?? 0) + (cur.durationSec ?? 0);
      return scoreCur > scoreAcc ? cur : acc;
    });
    return {
      setSummary: formatSetShortSummary(best, match.trackingTypeSnapshot),
      weightKg: best.weightKg,
      reps: best.reps,
      durationSec: best.durationSec,
      distanceKm: best.distanceKm,
    };
  }
  return null;
}

export function computeProgressionSuggestion(
  sessions: WorkoutSessionRecord[],
  sessionExercises: SessionExerciseRecord[],
  sessionSets: SessionSetRecord[],
  exerciseId: string,
  trackingType: TrackingType,
  targetRepsLabel?: string | null,
): ProgressionSuggestion | null {
  if (trackingType !== 'weight_reps' && trackingType !== 'bodyweight_reps') return null;

  const finished = sessions
    .filter((s) => s.finishedAtEpochMs !== null)
    .sort((a, b) => (b.finishedAtEpochMs ?? b.startedAtEpochMs) - (a.finishedAtEpochMs ?? a.startedAtEpochMs));

  const exBySession = new Map<string, SessionExerciseRecord[]>();
  for (const se of sessionExercises) {
    const list = exBySession.get(se.sessionId) ?? [];
    list.push(se);
    exBySession.set(se.sessionId, list);
  }
  const setsByEx = new Map<string, SessionSetRecord[]>();
  for (const st of sessionSets) {
    const list = setsByEx.get(st.sessionExerciseId) ?? [];
    list.push(st);
    setsByEx.set(st.sessionExerciseId, list);
  }

  let completed: SessionSetRecord[] | null = null;
  for (const s of finished) {
    const match = (exBySession.get(s.id) ?? []).find((se) => se.exerciseId === exerciseId);
    if (!match) continue;
    const allCompleted = (setsByEx.get(match.id) ?? []).filter((st) => st.isCompleted);
    if (allCompleted.length === 0) continue;
    const working = allCompleted.filter((st) => st.setType === 'working');
    completed = working.length > 0 ? working : allCompleted;
    break;
  }
  if (!completed) return null;

  const [lower, upper] = parseRepRange(targetRepsLabel);
  if (trackingType === 'bodyweight_reps') {
    const maxReps = Math.max(...completed.map((c) => c.reps ?? 0));
    if (maxReps <= 0) return null;
    const nextReps = maxReps + 1;
    return {
      suggestedWeightKg: null,
      suggestedReps: nextReps,
      labelPtBr: `Meta: ${nextReps} reps`,
      reasonPtBr: 'Tente +1 repetição em relação à última sessão.',
    };
  }

  const valid = completed.filter((st) => (st.weightKg ?? 0) > 0 && (st.reps ?? 0) > 0);
  if (valid.length === 0) return null;

  const topWeight = Math.max(...valid.map((v) => v.weightKg!));
  const atTop = valid.filter((v) => Math.abs(v.weightKg! - topWeight) < 0.05);
  const minReps = Math.min(...atTop.map((v) => v.reps!));
  const maxReps = Math.max(...atTop.map((v) => v.reps!));

  const maxedOut = atTop.some(
    (v) =>
      v.effortValue !== null &&
      ((v.effortType === 'rpe' && v.effortValue >= 9.5) || (v.effortType === 'rir' && v.effortValue <= 0.5)),
  );
  if (maxedOut) {
    return {
      suggestedWeightKg: topWeight,
      suggestedReps: maxReps,
      labelPtBr: `Meta: ${formatWeightKg(topWeight)} × ${maxReps}`,
      reasonPtBr: 'Esforço máximo na última sessão — consolide a carga.',
    };
  }

  if (minReps >= upper) {
    const inc = topWeight >= 20 ? 2.5 : 1;
    const nextW = Math.round((topWeight + inc) * 2) / 2;
    return {
      suggestedWeightKg: nextW,
      suggestedReps: lower,
      labelPtBr: `Meta: ${formatWeightKg(nextW)} × ${lower}`,
      reasonPtBr: `Você bateu ${minReps}+ reps na última — suba +${formatWeightKg(inc)}.`,
    };
  }

  const nextReps = maxReps + 1;
  return {
    suggestedWeightKg: topWeight,
    suggestedReps: nextReps,
    labelPtBr: `Meta: ${formatWeightKg(topWeight)} × ${nextReps}`,
    reasonPtBr: `Tente +1 rep mantendo ${formatWeightKg(topWeight)}.`,
  };
}

export function generateWarmupSets(workingWeightKg: number, stepKg = 2.5): WarmupSetTarget[] {
  const safeStep = stepKg > 0 ? stepKg : 2.5;
  const roundToStep = (val: number) => Math.max(0, Math.round(val / safeStep) * safeStep);
  if (!Number.isFinite(workingWeightKg) || workingWeightKg <= 0) {
    return [
      { weightKg: 0, reps: 12, label: 'Mobilidade / carga leve' },
      { weightKg: 0, reps: 8, label: 'Ativação' },
    ];
  }
  const specs: Array<{ pct: number; reps: number; label: string }> =
    workingWeightKg >= 40
      ? [
          { pct: 0.4, reps: 10, label: '40%' },
          { pct: 0.6, reps: 6, label: '60%' },
          { pct: 0.8, reps: 3, label: '80%' },
        ]
      : [
          { pct: 0.5, reps: 10, label: '50%' },
          { pct: 0.75, reps: 5, label: '75%' },
        ];
  return specs.map((sp) => ({
    weightKg: roundToStep(workingWeightKg * sp.pct),
    reps: sp.reps,
    label: sp.label,
  }));
}

export function detectLivePr(
  finishedSessions: WorkoutSessionRecord[],
  allSessionExercises: SessionExerciseRecord[],
  allSessionSets: SessionSetRecord[],
  candidate: {
    exerciseId: string | null;
    weightKg: number | null;
    reps: number | null;
    setType: SessionSetRecord['setType'];
    excludeSetId?: string;
  },
): LivePrCheckResult {
  const empty: LivePrCheckResult = { isWeightPr: false, is1RmPr: false, isAnyPr: false, labelPtBr: '' };
  if (!candidate.exerciseId || candidate.setType === 'warmup') return empty;
  if (!candidate.weightKg || !candidate.reps || candidate.weightKg <= 0 || candidate.reps <= 0) return empty;

  const finishedIds = new Set(finishedSessions.filter((s) => s.finishedAtEpochMs !== null).map((s) => s.id));
  const matchingExIds = new Set(
    allSessionExercises
      .filter((se) => finishedIds.has(se.sessionId) && se.exerciseId === candidate.exerciseId)
      .map((se) => se.id),
  );

  let prevBestWeight = 0;
  let prevBest1Rm = 0;
  let hadPrior = false;
  for (const st of allSessionSets) {
    if (st.id === candidate.excludeSetId) continue;
    if (!matchingExIds.has(st.sessionExerciseId)) continue;
    if (!st.isCompleted || st.setType === 'warmup') continue;
    if (!st.weightKg || !st.reps || st.weightKg <= 0 || st.reps <= 0) continue;
    hadPrior = true;
    if (st.weightKg > prevBestWeight) prevBestWeight = st.weightKg;
    const rm = estimateOneRepMaxKg(st.weightKg, st.reps);
    if (rm > prevBest1Rm) prevBest1Rm = rm;
  }
  if (!hadPrior) return empty;

  const cur1Rm = estimateOneRepMaxKg(candidate.weightKg, candidate.reps);
  const isWeightPr = candidate.weightKg > prevBestWeight + 0.01;
  const is1RmPr = cur1Rm > prevBest1Rm + 0.1;
  if (!isWeightPr && !is1RmPr) return empty;

  const labelPtBr =
    isWeightPr && is1RmPr
      ? 'Novo PR de carga e 1RM!'
      : isWeightPr
        ? 'Novo PR de carga!'
        : 'Novo PR de 1RM!';
  return { isWeightPr, is1RmPr, isAnyPr: true, labelPtBr };
}

export function rankSwapCandidates(
  exercises: ExerciseRecord[],
  currentExercise: ExerciseRecord,
): ExerciseRecord[] {
  return exercises
    .filter((ex) => !ex.isArchived && ex.id !== currentExercise.id)
    .sort((a, b) => {
      const aSameMuscle = a.primaryMuscle === currentExercise.primaryMuscle ? 1 : 0;
      const bSameMuscle = b.primaryMuscle === currentExercise.primaryMuscle ? 1 : 0;
      if (aSameMuscle !== bSameMuscle) return bSameMuscle - aSameMuscle;

      const aFav = a.isFavorite ? 1 : 0;
      const bFav = b.isFavorite ? 1 : 0;
      if (aFav !== bFav) return bFav - aFav;

      const aAltEq = a.equipment !== currentExercise.equipment ? 1 : 0;
      const bAltEq = b.equipment !== currentExercise.equipment ? 1 : 0;
      if (aAltEq !== bAltEq) return bAltEq - aAltEq;

      return a.name.localeCompare(b.name, 'pt-BR');
    });
}

function mondayStartKey(date: Date): string {
  const copy = new Date(date.getFullYear(), date.getMonth(), date.getDate());
  const day = copy.getDay(); // 0=Sun..6=Sat
  const diff = day === 0 ? -6 : 1 - day;
  copy.setDate(copy.getDate() + diff);
  return todayLocalDateIso(copy);
}

function addDays(dateKey: string, delta: number): string {
  const [y, m, d] = dateKey.split('-').map(Number);
  const dt = new Date(y, m - 1, d);
  dt.setDate(dt.getDate() + delta);
  return todayLocalDateIso(dt);
}

export function computeWeeklyRoutineSummary(
  templates: WorkoutTemplateRecord[],
  sessions: WorkoutSessionRecord[],
  weeklyGoal: number,
  today = new Date(),
): WeeklyRoutineSummary {
  const safeGoal = Math.max(1, Math.min(7, weeklyGoal));
  const finished = sessions.filter((s) => s.finishedAtEpochMs !== null);
  const distinctDays = new Set<string>();
  for (const s of finished) {
    distinctDays.add(todayLocalDateIso(new Date(s.finishedAtEpochMs!)));
  }

  const thisMonday = mondayStartKey(today);
  const trainedWeekdays: boolean[] = [];
  let workoutsThisWeek = 0;
  for (let i = 0; i < 7; i++) {
    const ok = distinctDays.has(addDays(thisMonday, i));
    trainedWeekdays.push(ok);
    if (ok) workoutsThisWeek++;
  }

  const byWeek = new Map<string, Set<string>>();
  for (const dayKey of distinctDays) {
    const [y, m, d] = dayKey.split('-').map(Number);
    const wk = mondayStartKey(new Date(y, m - 1, d));
    const set = byWeek.get(wk) ?? new Set<string>();
    set.add(dayKey);
    byWeek.set(wk, set);
  }

  let cursor = workoutsThisWeek >= safeGoal ? thisMonday : addDays(thisMonday, -7);
  let currentWeekStreak = 0;
  while ((byWeek.get(cursor)?.size ?? 0) >= safeGoal) {
    currentWeekStreak++;
    cursor = addDays(cursor, -7);
  }

  const sortedMetWeeks = Array.from(byWeek.entries())
    .filter(([, set]) => set.size >= safeGoal)
    .map(([wk]) => wk)
    .sort();
  let bestWeekStreak = 0;
  let run = 0;
  let prevWk: string | null = null;
  for (const wk of sortedMetWeeks) {
    run = prevWk && addDays(prevWk, 7) === wk ? run + 1 : 1;
    if (run > bestWeekStreak) bestWeekStreak = run;
    prevWk = wk;
  }

  const sortedTemplates = [...templates].sort((a, b) => a.sortOrder - b.sortOrder);
  let suggestedNextTemplate: WorkoutTemplateRecord | null = null;
  if (sortedTemplates.length > 0) {
    const lastFromTemplate = [...finished]
      .sort((a, b) => (b.finishedAtEpochMs ?? 0) - (a.finishedAtEpochMs ?? 0))
      .find((s) => s.templateId && sortedTemplates.some((t) => t.id === s.templateId));
    if (!lastFromTemplate?.templateId) {
      suggestedNextTemplate = sortedTemplates[0];
    } else {
      const idx = sortedTemplates.findIndex((t) => t.id === lastFromTemplate.templateId);
      suggestedNextTemplate = sortedTemplates[(idx + 1) % sortedTemplates.length];
    }
  }

  return {
    workoutsThisWeek,
    weeklyGoal: safeGoal,
    currentWeekStreak,
    bestWeekStreak,
    trainedWeekdays,
    suggestedNextTemplate,
  };
}

export function computeWeeklyMuscleVolume(
  sessions: WorkoutSessionRecord[],
  sessionExercises: SessionExerciseRecord[],
  sessionSets: SessionSetRecord[],
  nowMs = Date.now(),
): MuscleWeeklyVolume[] {
  const cutoff = nowMs - 7 * 86_400_000;
  const recentIds = new Set(
    sessions
      .filter((s) => s.finishedAtEpochMs !== null && s.finishedAtEpochMs >= cutoff)
      .map((s) => s.id),
  );
  const completedByEx = new Map<string, number>();
  for (const st of sessionSets) {
    if (!st.isCompleted || st.setType === 'warmup') continue;
    completedByEx.set(st.sessionExerciseId, (completedByEx.get(st.sessionExerciseId) ?? 0) + 1);
  }
  const counts = new Map<MuscleGroup, number>();
  for (const se of sessionExercises) {
    if (!recentIds.has(se.sessionId)) continue;
    const cnt = completedByEx.get(se.id) ?? 0;
    if (cnt > 0) {
      counts.set(se.muscleGroupSnapshot, (counts.get(se.muscleGroupSnapshot) ?? 0) + cnt);
    }
  }
  return Array.from(counts.entries())
    .map(([muscle, completedWorkingSets]) => ({ muscle, completedWorkingSets }))
    .sort((a, b) => b.completedWorkingSets - a.completedWorkingSets);
}

export function computeExerciseProgressSeries(
  sessions: WorkoutSessionRecord[],
  sessionExercises: SessionExerciseRecord[],
  sessionSets: SessionSetRecord[],
  exerciseKeyOrId: string,
): ExerciseProgressPoint[] {
  const finished = sessions
    .filter((s) => s.finishedAtEpochMs !== null)
    .sort((a, b) => a.startedAtEpochMs - b.startedAtEpochMs);

  const exBySession = new Map<string, SessionExerciseRecord[]>();
  for (const se of sessionExercises) {
    const list = exBySession.get(se.sessionId) ?? [];
    list.push(se);
    exBySession.set(se.sessionId, list);
  }
  const setsByEx = new Map<string, SessionSetRecord[]>();
  for (const st of sessionSets) {
    const list = setsByEx.get(st.sessionExerciseId) ?? [];
    list.push(st);
    setsByEx.set(st.sessionExerciseId, list);
  }

  const points: ExerciseProgressPoint[] = [];
  for (const s of finished) {
    const matching = (exBySession.get(s.id) ?? []).filter(
      (se) => se.exerciseId === exerciseKeyOrId || se.exerciseNameSnapshot.toLowerCase() === exerciseKeyOrId.toLowerCase(),
    );
    if (matching.length === 0) continue;
    const completed = matching
      .flatMap((m) => setsByEx.get(m.id) ?? [])
      .filter((st) => st.isCompleted && st.setType !== 'warmup');
    if (completed.length === 0) continue;
    const maxWeightKg = Math.max(0, ...completed.map((c) => c.weightKg ?? 0));
    const estimated1RmKg = Math.max(
      0,
      ...completed.map((c) => estimateOneRepMaxKg(c.weightKg ?? 0, c.reps ?? 0)),
    );
    const totalVolumeKg = computeSessionVolumeKg(completed);
    const best = completed.reduce((acc, cur) =>
      estimateOneRepMaxKg(cur.weightKg ?? 0, cur.reps ?? 0) >
      estimateOneRepMaxKg(acc.weightKg ?? 0, acc.reps ?? 0)
        ? cur
        : acc,
    );
    points.push({
      sessionId: s.id,
      dateEpochMs: s.startedAtEpochMs,
      dateLabel: new Date(s.startedAtEpochMs).toLocaleDateString('pt-BR'),
      maxWeightKg,
      estimated1RmKg,
      totalVolumeKg,
      bestSetSummary: formatSetShortSummary(best, matching[0].trackingTypeSnapshot),
    });
  }
  return points;
}
