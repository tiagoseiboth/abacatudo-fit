import type { PersonalRecordSummary, SessionExerciseRecord, SessionSetRecord } from './models';

export function normalizeSearchText(input: string): string {
  return input
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .toLowerCase()
    .trim();
}

export function estimateOneRepMaxKg(weightKg: number, reps: number): number {
  if (!Number.isFinite(weightKg) || !Number.isFinite(reps) || weightKg <= 0 || reps <= 0) {
    return 0;
  }
  if (reps === 1) return Number(weightKg.toFixed(1));
  return Number((weightKg * (1 + reps / 30)).toFixed(1));
}

export function computeSetVolumeKg(set: Pick<SessionSetRecord, 'weightKg' | 'reps' | 'isCompleted' | 'setType'>): number {
  if (!set.isCompleted || set.setType === 'warmup') return 0;
  if (!set.weightKg || !set.reps || set.weightKg <= 0 || set.reps <= 0) return 0;
  return set.weightKg * set.reps;
}

export function computeSessionVolumeKg(sets: Array<Pick<SessionSetRecord, 'weightKg' | 'reps' | 'isCompleted' | 'setType'>>): number {
  return Math.round(sets.reduce((acc, s) => acc + computeSetVolumeKg(s), 0));
}

export function computePersonalRecords(
  exercises: SessionExerciseRecord[],
  sets: SessionSetRecord[],
): PersonalRecordSummary[] {
  const byExId = new Map<string, SessionExerciseRecord>();
  for (const ex of exercises) {
    byExId.set(ex.id, ex);
  }

  const bestMap = new Map<string, PersonalRecordSummary>();
  for (const s of sets) {
    if (!s.isCompleted || s.setType === 'warmup') continue;
    if (!s.weightKg || !s.reps || s.weightKg <= 0 || s.reps <= 0) continue;
    const ex = byExId.get(s.sessionExerciseId);
    if (!ex) continue;

    const key = ex.exerciseId || normalizeSearchText(ex.exerciseNameSnapshot);
    const e1rm = estimateOneRepMaxKg(s.weightKg, s.reps);
    const current = bestMap.get(key);
    if (
      !current ||
      e1rm > current.estimated1RmKg ||
      (e1rm === current.estimated1RmKg && s.weightKg > current.bestWeightKg)
    ) {
      bestMap.set(key, {
        exerciseKey: key,
        exerciseName: ex.exerciseNameSnapshot,
        bestWeightKg: s.weightKg,
        bestReps: s.reps,
        estimated1RmKg: e1rm,
        achievedAtEpochMs: s.completedAtEpochMs ?? 0,
      });
    }
  }

  return Array.from(bestMap.values()).sort((a, b) => b.estimated1RmKg - a.estimated1RmKg);
}

export function formatDurationMmSs(totalSec: number): string {
  const safe = Math.max(0, Math.floor(totalSec));
  const mins = Math.floor(safe / 60);
  const secs = safe % 60;
  return `${String(mins).padStart(2, '0')}:${String(secs).padStart(2, '0')}`;
}

export function formatDurationHuman(totalSec: number): string {
  const safe = Math.max(0, Math.floor(totalSec));
  const hours = Math.floor(safe / 3600);
  const mins = Math.floor((safe % 3600) / 60);
  if (hours > 0) return `${hours}h ${String(mins).padStart(2, '0')}m`;
  return `${mins} min`;
}

export function formatBytes(bytes: number): string {
  if (!Number.isFinite(bytes) || bytes <= 0) return '0 B';
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
}

export function todayLocalDateIso(now = new Date()): string {
  const y = now.getFullYear();
  const m = String(now.getMonth() + 1).padStart(2, '0');
  const d = String(now.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

export async function sha256Hex(data: ArrayBuffer | Uint8Array | string): Promise<string> {
  const bytes =
    typeof data === 'string'
      ? new TextEncoder().encode(data)
      : data instanceof Uint8Array
        ? data
        : new Uint8Array(data);
  const buffer = bytes.buffer.slice(bytes.byteOffset, bytes.byteOffset + bytes.byteLength) as ArrayBuffer;
  const digest = await crypto.subtle.digest('SHA-256', buffer);
  const arr = new Uint8Array(digest);
  return Array.from(arr)
    .map((b) => b.toString(16).padStart(2, '0'))
    .join('');
}

export function createUuid(prefix = ''): string {
  const id =
    typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function'
      ? crypto.randomUUID()
      : `${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 10)}`;
  return prefix ? `${prefix}_${id}` : id;
}
