import type {
  AppPreferencesRecord,
  BodyMeasurementRecord,
  BodyPoseTag,
  CheckinSyncStatus,
  EffortType,
  ExerciseMediaRecord,
  ExerciseMediaType,
  ExerciseRecord,
  MuscleGroup,
  PendingCheckinRecord,
  ProgressPhotoRecord,
  SessionExerciseRecord,
  SessionSetRecord,
  SetType,
  TemplateExerciseRecord,
  ThemeMode,
  TrackingType,
  ViewPairType,
  WorkoutCategory,
  WorkoutPhotoSource,
  WorkoutSessionRecord,
  WorkoutTemplateRecord,
} from '../../domain/models';

export const BACKUP_SCHEMA_VERSION = 1;
export const BACKUP_APP_ID = 'com.abacatudo.fit';

/** Espelha exatamente `BackupMediaFileEntry` em BackupPayloadModels.kt */
export interface BackupMediaFileEntry {
  relativePath: string;
  sha256: string;
  sizeBytes: number;
  contentType: string;
}

/** Espelha exatamente `BackupManifestDto` em BackupPayloadModels.kt */
export interface BackupManifestDto {
  schemaVersion: number;
  appId: string;
  exportedAtIso: string;
  appVersionName: string;
  sessionsCount: number;
  templatesCount: number;
  exercisesCount: number;
  progressPhotosCount: number;
  checkinPhotosCount: number;
  dataJsonSha256: string;
  totalMediaBytes: number;
  mediaFiles: BackupMediaFileEntry[];
  includesWorkouts: boolean;
  includesCheckins: boolean;
  includesBodyEvolution: boolean;
}

export interface BackupPreferencesDto {
  themeMode: string;
  defaultRestSec: number;
  autoStartRestTimer: boolean;
  restSoundEnabled: boolean;
  restVibrationEnabled: boolean;
  showRpeColumnDefault: boolean;
  keepScreenOnDuringWorkout?: boolean;
  quickWeightStepKg?: number;
  includeVideosInCloudBackup: boolean;
  autoBackupWifiEnabled: boolean;
  backupWorkoutsEnabled: boolean;
  backupCheckinsEnabled: boolean;
  backupBodyEvolutionEnabled: boolean;
  weeklyWorkoutGoal: number;
}

export interface BackupExerciseDto {
  id: string;
  slug: string;
  name: string;
  primaryMuscle: string;
  secondaryMusclesCsv: string;
  equipment: string;
  trackingType: string;
  illustrationKey: string;
  viewPairType: string;
  instructionsText: string;
  commonMistakesText: string;
  defaultRestSec: number;
  externalVideoUrl: string | null;
  notes: string;
  isCustom: number;
  isFavorite?: number;
  isArchived: number;
  updatedAtEpochMs: number;
}

export interface BackupExerciseMediaDto {
  id: string;
  exerciseId: string;
  mediaType: string;
  relativePath: string;
  fileSizeBytes: number;
  createdAtEpochMs: number;
}

export interface BackupTemplateDto {
  id: string;
  name: string;
  description: string;
  defaultCategory: string;
  sortOrder: number;
  updatedAtEpochMs: number;
}

export interface BackupTemplateExerciseDto {
  id: string;
  templateId: string;
  exerciseId: string;
  orderIndex: number;
  supersetGroupId: string | null;
  targetSetsCount: number;
  targetRepsLabel: string;
  targetDurationSec: number | null;
  restSec: number;
  notes: string;
}

export interface BackupSessionDto {
  id: string;
  templateId: string | null;
  title: string;
  category: string;
  startedAtEpochMs: number;
  finishedAtEpochMs: number | null;
  durationSec: number;
  notes: string;
  linkedCheckinId: string | null;
  checkinLocalPhotoPath: string | null;
  updatedAtEpochMs: number;
}

export interface BackupSessionExerciseDto {
  id: string;
  sessionId: string;
  exerciseId: string | null;
  exerciseNameSnapshot: string;
  trackingTypeSnapshot: string;
  muscleGroupSnapshot: string;
  orderIndex: number;
  supersetGroupId: string | null;
  restSec: number;
  notes: string;
}

export interface BackupSessionSetDto {
  id: string;
  sessionExerciseId: string;
  orderIndex: number;
  setType: string;
  weightKg: number | null;
  reps: number | null;
  durationSec: number | null;
  distanceKm: number | null;
  effortType: string | null;
  effortValue: number | null;
  isCompleted: number;
  completedAtEpochMs: number | null;
}

export interface BackupBodyMeasurementDto {
  id: string;
  measuredDate: string;
  weightKg: number | null;
  bodyFatPercent: number | null;
  chestCm: number | null;
  waistCm: number | null;
  hipCm: number | null;
  armCm: number | null;
  thighCm: number | null;
  calfCm: number | null;
  notes: string;
  updatedAtEpochMs: number;
}

export interface BackupProgressPhotoDto {
  id: string;
  takenDate: string;
  poseTag: string;
  relativePath: string;
  notes: string;
  createdAtEpochMs: number;
}

export interface BackupPendingCheckinDto {
  checkinId: string;
  sessionId: string;
  userId: string;
  workoutDate: string;
  category: string;
  durationMin: number | null;
  caption: string;
  localPhotoPath: string;
  photoSource: string;
  exifTakenAtIso: string | null;
  isRetroactive: number;
  groupIdsCsv: string;
  includeExercises: number;
  includeLoads: number;
  workoutDetailsJson: string | null;
  syncStatus: string;
  attemptCount: number;
  lastError: string | null;
  queuedAtEpochMs: number;
}

/** Espelha exatamente `BackupDataPayloadDto` em BackupPayloadModels.kt */
export interface BackupDataPayloadDto {
  schemaVersion: number;
  preferences: BackupPreferencesDto;
  exercises: BackupExerciseDto[];
  exerciseMedia: BackupExerciseMediaDto[];
  templates: BackupTemplateDto[];
  templateExercises: BackupTemplateExerciseDto[];
  sessions: BackupSessionDto[];
  sessionExercises: BackupSessionExerciseDto[];
  sessionSets: BackupSessionSetDto[];
  bodyMeasurements: BackupBodyMeasurementDto[];
  progressPhotos: BackupProgressPhotoDto[];
  pendingCheckins: BackupPendingCheckinDto[];
}

export interface RemoteBackupMetadata {
  userId: string;
  schemaVersion: number;
  sessionsCount: number;
  mediaCount: number;
  totalBytes: number;
  manifestSha256: string;
  updatedAtIso: string;
}

export interface BackupLocalSnapshot {
  preferences: AppPreferencesRecord;
  exercises: ExerciseRecord[];
  exerciseMedia: ExerciseMediaRecord[];
  templates: WorkoutTemplateRecord[];
  templateExercises: TemplateExerciseRecord[];
  sessions: WorkoutSessionRecord[];
  sessionExercises: SessionExerciseRecord[];
  sessionSets: SessionSetRecord[];
  bodyMeasurements: BodyMeasurementRecord[];
  progressPhotos: ProgressPhotoRecord[];
  pendingCheckins: PendingCheckinRecord[];
}

export function toBackupPayloadDto(snapshot: BackupLocalSnapshot): BackupDataPayloadDto {
  const p = snapshot.preferences;
  return {
    schemaVersion: BACKUP_SCHEMA_VERSION,
    preferences: {
      themeMode: p.themeMode,
      defaultRestSec: p.defaultRestSec,
      autoStartRestTimer: p.autoStartRestTimer,
      restSoundEnabled: p.restSoundEnabled,
      restVibrationEnabled: p.restVibrationEnabled,
      showRpeColumnDefault: p.showRpeColumnDefault,
      keepScreenOnDuringWorkout: p.keepScreenOnDuringWorkout,
      quickWeightStepKg: p.quickWeightStepKg,
      includeVideosInCloudBackup: p.includeVideosInCloudBackup,
      autoBackupWifiEnabled: true,
      backupWorkoutsEnabled: true,
      backupCheckinsEnabled: true,
      backupBodyEvolutionEnabled: true,
      weeklyWorkoutGoal: p.weeklyWorkoutGoal,
    },
    exercises: snapshot.exercises.map((ex) => ({
      id: ex.id,
      slug: ex.slug,
      name: ex.name,
      primaryMuscle: ex.primaryMuscle,
      secondaryMusclesCsv: ex.secondaryMuscles.join(','),
      equipment: ex.equipment,
      trackingType: ex.trackingType,
      illustrationKey: ex.illustrationKey,
      viewPairType: ex.viewPairType,
      instructionsText: ex.instructionsText,
      commonMistakesText: ex.commonMistakesText,
      defaultRestSec: ex.defaultRestSec,
      externalVideoUrl: ex.externalVideoUrl,
      notes: ex.notes,
      isCustom: ex.isCustom ? 1 : 0,
      isFavorite: ex.isFavorite ? 1 : 0,
      isArchived: ex.isArchived ? 1 : 0,
      updatedAtEpochMs: ex.updatedAtEpochMs,
    })),
    exerciseMedia: snapshot.exerciseMedia.map((m) => ({ ...m })),
    templates: snapshot.templates.map((t) => ({ ...t })),
    templateExercises: snapshot.templateExercises.map((te) => ({ ...te })),
    sessions: snapshot.sessions.map((s) => ({ ...s })),
    sessionExercises: snapshot.sessionExercises.map((se) => ({ ...se })),
    sessionSets: snapshot.sessionSets.map((st) => ({
      ...st,
      isCompleted: st.isCompleted ? 1 : 0,
    })),
    bodyMeasurements: snapshot.bodyMeasurements.map((b) => ({ ...b })),
    progressPhotos: snapshot.progressPhotos.map((ph) => ({ ...ph })),
    pendingCheckins: snapshot.pendingCheckins.map((c) => ({
      ...c,
      isRetroactive: c.isRetroactive ? 1 : 0,
      includeExercises: c.includeExercises ? 1 : 0,
      includeLoads: c.includeLoads ? 1 : 0,
    })),
  };
}

export function fromBackupPayloadDto(
  dto: BackupDataPayloadDto,
  currentPrefs: AppPreferencesRecord,
): BackupLocalSnapshot {
  return {
    preferences: {
      ...currentPrefs,
      themeMode: (dto.preferences.themeMode as ThemeMode) || currentPrefs.themeMode,
      defaultRestSec: dto.preferences.defaultRestSec ?? 90,
      autoStartRestTimer: dto.preferences.autoStartRestTimer ?? true,
      restSoundEnabled: dto.preferences.restSoundEnabled ?? true,
      restVibrationEnabled: dto.preferences.restVibrationEnabled ?? true,
      showRpeColumnDefault: dto.preferences.showRpeColumnDefault ?? false,
      keepScreenOnDuringWorkout: dto.preferences.keepScreenOnDuringWorkout ?? true,
      quickWeightStepKg:
        typeof dto.preferences.quickWeightStepKg === 'number' && dto.preferences.quickWeightStepKg > 0
          ? dto.preferences.quickWeightStepKg
          : 2.5,
      includeVideosInCloudBackup: dto.preferences.includeVideosInCloudBackup ?? true,
      autoBackupWifiEnabled: true,
      backupWorkoutsEnabled: true,
      backupCheckinsEnabled: true,
      backupBodyEvolutionEnabled: true,
      weeklyWorkoutGoal: dto.preferences.weeklyWorkoutGoal ?? 4,
    },
    exercises: (dto.exercises ?? []).map((ex) => ({
      id: ex.id,
      slug: ex.slug,
      name: ex.name,
      primaryMuscle: (ex.primaryMuscle as MuscleGroup) || 'chest',
      secondaryMuscles: ex.secondaryMusclesCsv
        ? (ex.secondaryMusclesCsv.split(',').filter(Boolean) as MuscleGroup[])
        : [],
      equipment: ex.equipment,
      trackingType: (ex.trackingType as TrackingType) || 'weight_reps',
      illustrationKey: ex.illustrationKey,
      viewPairType: (ex.viewPairType as ViewPairType) || 'lateral_front',
      instructionsText: ex.instructionsText,
      commonMistakesText: ex.commonMistakesText ?? '',
      defaultRestSec: ex.defaultRestSec ?? 90,
      externalVideoUrl: ex.externalVideoUrl ?? null,
      notes: ex.notes ?? '',
      isCustom: ex.isCustom === 1,
      isFavorite: ex.isFavorite === 1,
      isArchived: ex.isArchived === 1,
      updatedAtEpochMs: ex.updatedAtEpochMs ?? 0,
    })),
    exerciseMedia: (dto.exerciseMedia ?? []).map((m) => ({
      id: m.id,
      exerciseId: m.exerciseId,
      mediaType: (m.mediaType as ExerciseMediaType) || 'image',
      relativePath: m.relativePath,
      fileSizeBytes: m.fileSizeBytes ?? 0,
      createdAtEpochMs: m.createdAtEpochMs ?? 0,
    })),
    templates: (dto.templates ?? []).map((t) => ({
      id: t.id,
      name: t.name,
      description: t.description ?? '',
      defaultCategory: (t.defaultCategory as WorkoutCategory) || 'strength',
      sortOrder: t.sortOrder ?? 0,
      updatedAtEpochMs: t.updatedAtEpochMs ?? 0,
    })),
    templateExercises: (dto.templateExercises ?? []).map((te) => ({
      id: te.id,
      templateId: te.templateId,
      exerciseId: te.exerciseId,
      orderIndex: te.orderIndex ?? 0,
      supersetGroupId: te.supersetGroupId ?? null,
      targetSetsCount: te.targetSetsCount ?? 3,
      targetRepsLabel: te.targetRepsLabel ?? '8-12',
      targetDurationSec: te.targetDurationSec ?? null,
      restSec: te.restSec ?? 90,
      notes: te.notes ?? '',
    })),
    sessions: (dto.sessions ?? []).map((s) => ({
      id: s.id,
      templateId: s.templateId ?? null,
      title: s.title,
      category: (s.category as WorkoutCategory) || 'strength',
      startedAtEpochMs: s.startedAtEpochMs,
      finishedAtEpochMs: s.finishedAtEpochMs ?? null,
      durationSec: s.durationSec ?? 0,
      notes: s.notes ?? '',
      linkedCheckinId: s.linkedCheckinId ?? null,
      checkinLocalPhotoPath: s.checkinLocalPhotoPath ?? null,
      updatedAtEpochMs: s.updatedAtEpochMs ?? 0,
    })),
    sessionExercises: (dto.sessionExercises ?? []).map((se) => ({
      id: se.id,
      sessionId: se.sessionId,
      exerciseId: se.exerciseId ?? null,
      exerciseNameSnapshot: se.exerciseNameSnapshot,
      trackingTypeSnapshot: (se.trackingTypeSnapshot as TrackingType) || 'weight_reps',
      muscleGroupSnapshot: (se.muscleGroupSnapshot as MuscleGroup) || 'chest',
      orderIndex: se.orderIndex ?? 0,
      supersetGroupId: se.supersetGroupId ?? null,
      restSec: se.restSec ?? 90,
      notes: se.notes ?? '',
    })),
    sessionSets: (dto.sessionSets ?? []).map((st) => ({
      id: st.id,
      sessionExerciseId: st.sessionExerciseId,
      orderIndex: st.orderIndex ?? 0,
      setType: (st.setType as SetType) || 'working',
      weightKg: st.weightKg ?? null,
      reps: st.reps ?? null,
      durationSec: st.durationSec ?? null,
      distanceKm: st.distanceKm ?? null,
      effortType: (st.effortType as EffortType) ?? null,
      effortValue: st.effortValue ?? null,
      isCompleted: st.isCompleted === 1,
      completedAtEpochMs: st.completedAtEpochMs ?? null,
    })),
    bodyMeasurements: (dto.bodyMeasurements ?? []).map((b) => ({
      id: b.id,
      measuredDate: b.measuredDate,
      weightKg: b.weightKg ?? null,
      bodyFatPercent: b.bodyFatPercent ?? null,
      chestCm: b.chestCm ?? null,
      waistCm: b.waistCm ?? null,
      hipCm: b.hipCm ?? null,
      armCm: b.armCm ?? null,
      thighCm: b.thighCm ?? null,
      calfCm: b.calfCm ?? null,
      notes: b.notes ?? '',
      updatedAtEpochMs: b.updatedAtEpochMs ?? 0,
    })),
    progressPhotos: (dto.progressPhotos ?? []).map((ph) => ({
      id: ph.id,
      takenDate: ph.takenDate,
      poseTag: (ph.poseTag as BodyPoseTag) || 'front',
      relativePath: ph.relativePath,
      notes: ph.notes ?? '',
      createdAtEpochMs: ph.createdAtEpochMs ?? 0,
    })),
    pendingCheckins: (dto.pendingCheckins ?? []).map((c) => ({
      checkinId: c.checkinId,
      sessionId: c.sessionId,
      userId: c.userId,
      workoutDate: c.workoutDate,
      category: (c.category as WorkoutCategory) || 'strength',
      durationMin: c.durationMin ?? null,
      caption: c.caption ?? '',
      localPhotoPath: c.localPhotoPath,
      photoSource: (c.photoSource as WorkoutPhotoSource) || 'camera',
      exifTakenAtIso: c.exifTakenAtIso ?? null,
      isRetroactive: c.isRetroactive === 1,
      groupIdsCsv: c.groupIdsCsv ?? '',
      includeExercises: c.includeExercises === 1,
      includeLoads: c.includeLoads === 1,
      workoutDetailsJson: c.workoutDetailsJson ?? null,
      syncStatus: (c.syncStatus as CheckinSyncStatus) || 'PENDING',
      attemptCount: c.attemptCount ?? 0,
      lastError: c.lastError ?? null,
      queuedAtEpochMs: c.queuedAtEpochMs ?? 0,
    })),
  };
}

export function validateBackupManifest(raw: unknown): BackupManifestDto {
  if (!raw || typeof raw !== 'object') {
    throw new Error('Manifesto de backup inválido.');
  }
  const obj = raw as Partial<BackupManifestDto>;
  if (obj.appId !== BACKUP_APP_ID) {
    throw new Error(`Backup incompatível: appId=${String(obj.appId)}`);
  }
  if (obj.schemaVersion !== BACKUP_SCHEMA_VERSION) {
    throw new Error(`Versão de schema não suportada: ${String(obj.schemaVersion)}`);
  }
  if (typeof obj.dataJsonSha256 !== 'string' || !obj.dataJsonSha256) {
    throw new Error('Manifesto sem hash dataJsonSha256.');
  }
  return {
    schemaVersion: obj.schemaVersion,
    appId: obj.appId,
    exportedAtIso: String(obj.exportedAtIso ?? ''),
    appVersionName: String(obj.appVersionName ?? '1.8.0'),
    sessionsCount: Number(obj.sessionsCount ?? 0),
    templatesCount: Number(obj.templatesCount ?? 0),
    exercisesCount: Number(obj.exercisesCount ?? 0),
    progressPhotosCount: Number(obj.progressPhotosCount ?? 0),
    checkinPhotosCount: Number(obj.checkinPhotosCount ?? 0),
    dataJsonSha256: obj.dataJsonSha256,
    totalMediaBytes: Number(obj.totalMediaBytes ?? 0),
    mediaFiles: Array.isArray(obj.mediaFiles) ? obj.mediaFiles : [],
    includesWorkouts: obj.includesWorkouts ?? true,
    includesCheckins: obj.includesCheckins ?? true,
    includesBodyEvolution: obj.includesBodyEvolution ?? true,
  };
}

export function validateBackupDataPayload(raw: unknown): BackupDataPayloadDto {
  if (!raw || typeof raw !== 'object') {
    throw new Error('Payload de backup inválido.');
  }
  const obj = raw as Partial<BackupDataPayloadDto>;
  if (obj.schemaVersion !== BACKUP_SCHEMA_VERSION) {
    throw new Error(`Versão de dados não suportada: ${String(obj.schemaVersion)}`);
  }
  return {
    schemaVersion: obj.schemaVersion,
    preferences: obj.preferences ?? {
      themeMode: 'system',
      defaultRestSec: 90,
      autoStartRestTimer: true,
      restSoundEnabled: true,
      restVibrationEnabled: true,
      showRpeColumnDefault: false,
      includeVideosInCloudBackup: true,
      autoBackupWifiEnabled: true,
      backupWorkoutsEnabled: true,
      backupCheckinsEnabled: true,
      backupBodyEvolutionEnabled: true,
      weeklyWorkoutGoal: 4,
    },
    exercises: Array.isArray(obj.exercises) ? obj.exercises : [],
    exerciseMedia: Array.isArray(obj.exerciseMedia) ? obj.exerciseMedia : [],
    templates: Array.isArray(obj.templates) ? obj.templates : [],
    templateExercises: Array.isArray(obj.templateExercises) ? obj.templateExercises : [],
    sessions: Array.isArray(obj.sessions) ? obj.sessions : [],
    sessionExercises: Array.isArray(obj.sessionExercises) ? obj.sessionExercises : [],
    sessionSets: Array.isArray(obj.sessionSets) ? obj.sessionSets : [],
    bodyMeasurements: Array.isArray(obj.bodyMeasurements) ? obj.bodyMeasurements : [],
    progressPhotos: Array.isArray(obj.progressPhotos) ? obj.progressPhotos : [],
    pendingCheckins: Array.isArray(obj.pendingCheckins) ? obj.pendingCheckins : [],
  };
}

export function computeMissingMediaUploads(
  localMedia: BackupMediaFileEntry[],
  remoteMedia: BackupMediaFileEntry[],
): BackupMediaFileEntry[] {
  const remoteByPath = new Map(remoteMedia.map((m) => [m.relativePath, m.sha256]));
  return localMedia.filter((item) => remoteByPath.get(item.relativePath) !== item.sha256);
}

export function hasRemoteConflict(
  remote: RemoteBackupMetadata | null,
  lastSyncedManifestSha256: string | null,
  lastSyncedRemoteUpdatedAtIso: string | null,
): boolean {
  if (!remote) return false;
  if (!lastSyncedManifestSha256) {
    // Há backup remoto mas este aparelho nunca sincronizou com ele
    return remote.sessionsCount > 0 || remote.mediaCount > 0;
  }
  if (remote.manifestSha256 !== lastSyncedManifestSha256) return true;
  if (
    lastSyncedRemoteUpdatedAtIso &&
    remote.updatedAtIso &&
    remote.updatedAtIso > lastSyncedRemoteUpdatedAtIso
  ) {
    return true;
  }
  return false;
}
