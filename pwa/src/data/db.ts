import Dexie, { type EntityTable } from 'dexie';
import {
  DEFAULT_PREFERENCES,
  type ActiveTimerStateRecord,
  type AppPreferencesRecord,
  type AuthSessionRecord,
  type BodyMeasurementRecord,
  type ExerciseMediaRecord,
  type ExerciseRecord,
  type MediaBlobRecord,
  type PendingCheckinRecord,
  type ProgressPhotoRecord,
  type SessionExerciseRecord,
  type SessionSetRecord,
  type TemplateExerciseRecord,
  type WorkoutSessionRecord,
  type WorkoutTemplateRecord,
} from '../domain/models';

export class AbacatudoFitDb extends Dexie {
  exercises!: EntityTable<ExerciseRecord, 'id'>;
  exerciseMedia!: EntityTable<ExerciseMediaRecord, 'id'>;
  templates!: EntityTable<WorkoutTemplateRecord, 'id'>;
  templateExercises!: EntityTable<TemplateExerciseRecord, 'id'>;
  sessions!: EntityTable<WorkoutSessionRecord, 'id'>;
  sessionExercises!: EntityTable<SessionExerciseRecord, 'id'>;
  sessionSets!: EntityTable<SessionSetRecord, 'id'>;
  bodyMeasurements!: EntityTable<BodyMeasurementRecord, 'id'>;
  progressPhotos!: EntityTable<ProgressPhotoRecord, 'id'>;
  pendingCheckins!: EntityTable<PendingCheckinRecord, 'checkinId'>;
  mediaBlobs!: EntityTable<MediaBlobRecord, 'relativePath'>;
  preferences!: EntityTable<AppPreferencesRecord, 'id'>;
  authSession!: EntityTable<AuthSessionRecord, 'id'>;
  activeTimerState!: EntityTable<ActiveTimerStateRecord, 'id'>;

  constructor(name = 'abacatudo_fit_pwa_db') {
    super(name);
    this.version(1).stores({
      exercises: 'id, slug, primaryMuscle, isCustom, isArchived',
      exerciseMedia: 'id, exerciseId',
      templates: 'id, sortOrder, updatedAtEpochMs',
      templateExercises: 'id, templateId, exerciseId, orderIndex',
      sessions: 'id, templateId, startedAtEpochMs, finishedAtEpochMs',
      sessionExercises: 'id, sessionId, exerciseId, orderIndex',
      sessionSets: 'id, sessionExerciseId, orderIndex, isCompleted',
      bodyMeasurements: 'id, measuredDate, updatedAtEpochMs',
      progressPhotos: 'id, takenDate, poseTag, createdAtEpochMs',
      pendingCheckins: 'checkinId, sessionId, syncStatus, queuedAtEpochMs',
      mediaBlobs: 'relativePath, sha256',
      preferences: 'id',
      authSession: 'id',
      activeTimerState: 'id',
    });
    this.version(2)
      .stores({
        exercises: 'id, slug, primaryMuscle, isCustom, isFavorite, isArchived',
        exerciseMedia: 'id, exerciseId',
        templates: 'id, sortOrder, updatedAtEpochMs',
        templateExercises: 'id, templateId, exerciseId, orderIndex',
        sessions: 'id, templateId, startedAtEpochMs, finishedAtEpochMs',
        sessionExercises: 'id, sessionId, exerciseId, orderIndex',
        sessionSets: 'id, sessionExerciseId, orderIndex, isCompleted',
        bodyMeasurements: 'id, measuredDate, updatedAtEpochMs',
        progressPhotos: 'id, takenDate, poseTag, createdAtEpochMs',
        pendingCheckins: 'checkinId, sessionId, syncStatus, queuedAtEpochMs',
        mediaBlobs: 'relativePath, sha256',
        preferences: 'id',
        authSession: 'id',
        activeTimerState: 'id',
      })
      .upgrade(async (tx) => {
        await tx.table('exercises').toCollection().modify((ex: { isFavorite?: boolean }) => {
          if (typeof ex.isFavorite !== 'boolean') ex.isFavorite = false;
        });
        await tx.table('preferences').toCollection().modify((p: { keepScreenOnDuringWorkout?: boolean; quickWeightStepKg?: number }) => {
          if (typeof p.keepScreenOnDuringWorkout !== 'boolean') p.keepScreenOnDuringWorkout = true;
          if (typeof p.quickWeightStepKg !== 'number' || p.quickWeightStepKg <= 0) p.quickWeightStepKg = 2.5;
        });
      });
  }
}

export const db = new AbacatudoFitDb();

export async function ensurePreferences(database: AbacatudoFitDb = db): Promise<AppPreferencesRecord> {
  const existing = await database.preferences.get('default');
  if (existing) return existing;
  await database.preferences.put({ ...DEFAULT_PREFERENCES });
  return { ...DEFAULT_PREFERENCES };
}

export async function requestPersistentStorage(): Promise<boolean> {
  try {
    if (typeof navigator !== 'undefined' && navigator.storage?.persist) {
      return await navigator.storage.persist();
    }
  } catch {
    // Safari pode negar ou não suportar
  }
  return false;
}

export async function isLocalUserDataEmpty(database: AbacatudoFitDb = db): Promise<boolean> {
  const [sessionsCount, templatesCount, measurementsCount, photosCount] = await Promise.all([
    database.sessions.count(),
    database.templates.count(),
    database.bodyMeasurements.count(),
    database.progressPhotos.count(),
  ]);
  return sessionsCount === 0 && templatesCount === 0 && measurementsCount === 0 && photosCount === 0;
}
