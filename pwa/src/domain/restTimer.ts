export interface RestTimerSnapshot {
  restEndsAtEpochMs: number | null;
  totalDurationSec: number;
  label: string;
}

export function startRestTimer(durationSec: number, label = 'Descanso', nowMs = Date.now()): RestTimerSnapshot {
  const safeSec = Math.max(5, Math.min(900, Math.round(durationSec)));
  return {
    restEndsAtEpochMs: nowMs + safeSec * 1000,
    totalDurationSec: safeSec,
    label,
  };
}

export function computeRemainingSec(restEndsAtEpochMs: number | null, nowMs = Date.now()): number {
  if (restEndsAtEpochMs === null || !Number.isFinite(restEndsAtEpochMs)) return 0;
  const diffMs = restEndsAtEpochMs - nowMs;
  if (diffMs <= 0) return 0;
  return Math.ceil(diffMs / 1000);
}

export function adjustTimerEnd(
  current: RestTimerSnapshot,
  deltaSec: number,
  nowMs = Date.now(),
): RestTimerSnapshot {
  if (current.restEndsAtEpochMs === null) {
    return deltaSec > 0 ? startRestTimer(deltaSec, current.label, nowMs) : current;
  }
  const nextEnd = Math.max(nowMs, current.restEndsAtEpochMs + deltaSec * 1000);
  const nextTotal = Math.max(
    Math.ceil((nextEnd - nowMs) / 1000),
    current.totalDurationSec + (deltaSec > 0 ? deltaSec : 0),
  );
  return {
    ...current,
    restEndsAtEpochMs: nextEnd === nowMs ? null : nextEnd,
    totalDurationSec: nextTotal,
  };
}

export function isTimerExpired(restEndsAtEpochMs: number | null, nowMs = Date.now()): boolean {
  if (restEndsAtEpochMs === null) return false;
  return nowMs >= restEndsAtEpochMs;
}
