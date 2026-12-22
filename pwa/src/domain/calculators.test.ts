import { describe, expect, it } from 'vitest';
import {
  computePersonalRecords,
  computeSessionVolumeKg,
  estimateOneRepMaxKg,
  formatBytes,
  formatDurationMmSs,
  normalizeSearchText,
  sha256Hex,
} from './calculators';
import type { SessionExerciseRecord, SessionSetRecord } from './models';

describe('calculators', () => {
  it('normaliza acentos e caixa para busca pt-BR', () => {
    expect(normalizeSearchText('Elevação Lateral — Halteres')).toBe('elevacao lateral — halteres');
  });

  it('estima 1RM pela fórmula de Epley', () => {
    expect(estimateOneRepMaxKg(100, 1)).toBe(100);
    expect(estimateOneRepMaxKg(100, 10)).toBeCloseTo(133.3, 1);
    expect(estimateOneRepMaxKg(0, 10)).toBe(0);
    expect(estimateOneRepMaxKg(80, 0)).toBe(0);
  });

  it('ignora séries de aquecimento e não concluídas no volume', () => {
    const vol = computeSessionVolumeKg([
      { weightKg: 60, reps: 10, isCompleted: true, setType: 'warmup' },
      { weightKg: 100, reps: 8, isCompleted: true, setType: 'working' },
      { weightKg: 100, reps: 6, isCompleted: false, setType: 'working' },
      { weightKg: 80, reps: 10, isCompleted: true, setType: 'dropset' },
    ]);
    expect(vol).toBe(1600);
  });

  it('detecta PR por exercício considerando maior 1RM', () => {
    const exercises: SessionExerciseRecord[] = [
      {
        id: 'se1',
        sessionId: 's1',
        exerciseId: 'seed_supino_reto_barra',
        exerciseNameSnapshot: 'Supino reto com barra',
        trackingTypeSnapshot: 'weight_reps',
        muscleGroupSnapshot: 'chest',
        orderIndex: 0,
        supersetGroupId: null,
        restSec: 120,
        notes: '',
      },
    ];
    const sets: SessionSetRecord[] = [
      {
        id: 'st1',
        sessionExerciseId: 'se1',
        orderIndex: 0,
        setType: 'working',
        weightKg: 80,
        reps: 10,
        durationSec: null,
        distanceKm: null,
        effortType: null,
        effortValue: null,
        isCompleted: true,
        completedAtEpochMs: 1000,
      },
      {
        id: 'st2',
        sessionExerciseId: 'se1',
        orderIndex: 1,
        setType: 'working',
        weightKg: 100,
        reps: 5,
        durationSec: null,
        distanceKm: null,
        effortType: null,
        effortValue: null,
        isCompleted: true,
        completedAtEpochMs: 2000,
      },
    ];
    const prs = computePersonalRecords(exercises, sets);
    expect(prs).toHaveLength(1);
    expect(prs[0].bestWeightKg).toBe(100);
    expect(prs[0].bestReps).toBe(5);
    expect(prs[0].estimated1RmKg).toBeCloseTo(116.7, 1);
  });

  it('formata duração mm:ss e bytes corretamente', () => {
    expect(formatDurationMmSs(95)).toBe('01:35');
    expect(formatDurationMmSs(-5)).toBe('00:00');
    expect(formatBytes(512)).toBe('512 B');
    expect(formatBytes(2048)).toBe('2.0 KB');
  });

  it('calcula SHA-256 em hexadecimal minúsculo', async () => {
    const hash = await sha256Hex('abacatudo');
    expect(hash).toMatch(/^[a-f0-9]{64}$/);
    const hash2 = await sha256Hex('abacatudo');
    expect(hash2).toBe(hash);
  });
});
