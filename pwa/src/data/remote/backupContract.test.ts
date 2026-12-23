import { describe, expect, it } from 'vitest';
import { DEFAULT_PREFERENCES } from '../../domain/models';
import {
  BACKUP_APP_ID,
  computeMissingMediaUploads,
  fromBackupPayloadDto,
  hasRemoteConflict,
  toBackupPayloadDto,
  validateBackupDataPayload,
  validateBackupManifest,
} from './backupContract';

describe('backupContract (paridade Android BackupPayloadModels.kt)', () => {
  it('faz round-trip preservando inteiros booleanos (0/1) do Room/Android', () => {
    const payload = toBackupPayloadDto({
      preferences: DEFAULT_PREFERENCES,
      exercises: [
        {
          id: 'custom_1',
          slug: 'rosca_scott_custom',
          name: 'Rosca Scott Custom',
          primaryMuscle: 'biceps',
          secondaryMuscles: ['forearms'],
          equipment: 'Barra W',
          trackingType: 'weight_reps',
          illustrationKey: 'biceps_curl',
          viewPairType: 'lateral_front',
          instructionsText: 'Controle na descida.',
          commonMistakesText: '',
          defaultRestSec: 75,
          externalVideoUrl: null,
          notes: 'Banco no 3',
          isCustom: true,
          isFavorite: true,
          isArchived: false,
          updatedAtEpochMs: 1000,
        },
      ],
      exerciseMedia: [],
      templates: [],
      templateExercises: [],
      sessions: [],
      sessionExercises: [],
      sessionSets: [
        {
          id: 'set_1',
          sessionExerciseId: 'se_1',
          orderIndex: 0,
          setType: 'working',
          weightKg: 30,
          reps: 10,
          durationSec: null,
          distanceKm: null,
          effortType: 'rpe',
          effortValue: 8,
          isCompleted: true,
          completedAtEpochMs: 5000,
        },
      ],
      bodyMeasurements: [],
      progressPhotos: [],
      pendingCheckins: [],
    });

    expect(payload.exercises[0].isCustom).toBe(1);
    expect(payload.exercises[0].isFavorite).toBe(1);
    expect(payload.exercises[0].isArchived).toBe(0);
    expect(payload.exercises[0].secondaryMusclesCsv).toBe('forearms');
    expect(payload.sessionSets[0].isCompleted).toBe(1);

    const validated = validateBackupDataPayload(JSON.parse(JSON.stringify(payload)));
    const restored = fromBackupPayloadDto(validated, DEFAULT_PREFERENCES);
    expect(restored.exercises[0].isCustom).toBe(true);
    expect(restored.exercises[0].isFavorite).toBe(true);
    expect(restored.exercises[0].secondaryMuscles).toEqual(['forearms']);
    expect(restored.sessionSets[0].isCompleted).toBe(true);
  });

  it('lê backup legado v1.8.0 sem campos QoL aplicando defaults seguros', () => {
    const legacyJson = {
      schemaVersion: 1,
      preferences: {
        themeMode: 'dark',
        defaultRestSec: 75,
        autoStartRestTimer: true,
        restSoundEnabled: true,
        restVibrationEnabled: true,
        showRpeColumnDefault: false,
        includeVideosInCloudBackup: true,
        autoBackupWifiEnabled: true,
        backupWorkoutsEnabled: true,
        backupCheckinsEnabled: true,
        backupBodyEvolutionEnabled: true,
        weeklyWorkoutGoal: 5,
      },
      exercises: [
        {
          id: 'seed_supino_reto_barra',
          slug: 'supino_reto_barra',
          name: 'Supino reto com barra',
          primaryMuscle: 'chest',
          secondaryMusclesCsv: 'triceps,shoulders',
          equipment: 'Barra e banco reto',
          trackingType: 'weight_reps',
          illustrationKey: 'bench_press_flat',
          viewPairType: 'lateral_top',
          instructionsText: 'Desça até o peito.',
          commonMistakesText: '',
          defaultRestSec: 120,
          externalVideoUrl: null,
          notes: 'Antiga nota',
          isCustom: 0,
          isArchived: 0,
          updatedAtEpochMs: 100,
        },
      ],
    };
    const validated = validateBackupDataPayload(legacyJson);
    const restored = fromBackupPayloadDto(validated, DEFAULT_PREFERENCES);
    expect(restored.exercises[0].isFavorite).toBe(false);
    expect(restored.exercises[0].notes).toBe('Antiga nota');
    expect(restored.preferences.keepScreenOnDuringWorkout).toBe(true);
    expect(restored.preferences.quickWeightStepKg).toBe(2.5);
    expect(restored.preferences.weeklyWorkoutGoal).toBe(5);
  });

  it('deduplica mídias por relativePath + sha256', () => {
    const missing = computeMissingMediaUploads(
      [
        { relativePath: 'progress/a.jpg', sha256: 'hash_a', sizeBytes: 100, contentType: 'image/jpeg' },
        { relativePath: 'progress/b.jpg', sha256: 'hash_b', sizeBytes: 200, contentType: 'image/jpeg' },
        { relativePath: 'progress/c.jpg', sha256: 'hash_c_v2', sizeBytes: 300, contentType: 'image/jpeg' },
      ],
      [
        { relativePath: 'progress/a.jpg', sha256: 'hash_a', sizeBytes: 100, contentType: 'image/jpeg' },
        { relativePath: 'progress/c.jpg', sha256: 'hash_c_v1', sizeBytes: 250, contentType: 'image/jpeg' },
      ],
    );
    expect(missing.map((m) => m.relativePath)).toEqual(['progress/b.jpg', 'progress/c.jpg']);
  });

  it('detecta conflito remoto Android <-> iOS e rejeita manifesto incompatível', () => {
    expect(
      hasRemoteConflict(
        {
          userId: 'u1',
          schemaVersion: 1,
          sessionsCount: 10,
          mediaCount: 2,
          totalBytes: 5000,
          manifestSha256: 'remote_sha_new',
          updatedAtIso: '2026-12-21T20:00:00Z',
        },
        'local_sha_old',
        '2026-12-20T20:00:00Z',
      ),
    ).toBe(true);

    expect(
      hasRemoteConflict(
        {
          userId: 'u1',
          schemaVersion: 1,
          sessionsCount: 10,
          mediaCount: 2,
          totalBytes: 5000,
          manifestSha256: 'same_sha',
          updatedAtIso: '2026-12-20T20:00:00Z',
        },
        'same_sha',
        '2026-12-20T20:00:00Z',
      ),
    ).toBe(false);

    expect(() =>
      validateBackupManifest({ appId: 'other.app', schemaVersion: 1, dataJsonSha256: 'abc' }),
    ).toThrow(/incompatível/);

    const ok = validateBackupManifest({
      appId: BACKUP_APP_ID,
      schemaVersion: 1,
      dataJsonSha256: 'abc',
      exportedAtIso: '2026-12-21T20:00:00Z',
    });
    expect(ok.includesWorkouts).toBe(true);
    expect(ok.includesCheckins).toBe(true);
    expect(ok.includesBodyEvolution).toBe(true);
  });
});
