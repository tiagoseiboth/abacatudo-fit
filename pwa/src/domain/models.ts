export type MuscleGroup =
  | 'chest'
  | 'back'
  | 'shoulders'
  | 'biceps'
  | 'forearms'
  | 'triceps'
  | 'quads'
  | 'posterior_glutes'
  | 'calves'
  | 'core'
  | 'cardio'
  | 'mobility';

export const MUSCLE_GROUP_LABELS: Record<MuscleGroup, string> = {
  chest: 'Peito',
  back: 'Costas',
  shoulders: 'Ombros',
  biceps: 'Bíceps',
  forearms: 'Antebraço',
  triceps: 'Tríceps',
  quads: 'Quadríceps',
  posterior_glutes: 'Posterior e Glúteos',
  calves: 'Panturrilha',
  core: 'Abdômen e Core',
  cardio: 'Cardio',
  mobility: 'Alongamento & Mobilidade',
};

export const MUSCLE_GROUPS: MuscleGroup[] = Object.keys(MUSCLE_GROUP_LABELS) as MuscleGroup[];

export type TrackingType =
  | 'weight_reps'
  | 'bodyweight_reps'
  | 'duration_only'
  | 'duration_distance';

export const TRACKING_TYPE_LABELS: Record<TrackingType, string> = {
  weight_reps: 'Carga e Repetições',
  bodyweight_reps: 'Peso Corporal e Reps',
  duration_only: 'Tempo / Isometria',
  duration_distance: 'Tempo e Distância',
};

export type SetType = 'warmup' | 'working' | 'failure' | 'dropset';

export const SET_TYPE_META: Record<SetType, { shortCode: string; labelPtBr: string }> = {
  warmup: { shortCode: 'Aq', labelPtBr: 'Aquecimento' },
  working: { shortCode: 'S', labelPtBr: 'Trabalho' },
  failure: { shortCode: 'F', labelPtBr: 'Até a falha' },
  dropset: { shortCode: 'D', labelPtBr: 'Drop-set' },
};

export const SET_TYPES: SetType[] = ['warmup', 'working', 'failure', 'dropset'];

export type EffortType = 'rpe' | 'rir';
export type ViewPairType = 'lateral_top' | 'lateral_front';
export type WorkoutCategory = 'strength' | 'cardio' | 'running' | 'sport' | 'mobility' | 'other';

export const WORKOUT_CATEGORY_LABELS: Record<WorkoutCategory, string> = {
  strength: 'Musculação',
  cardio: 'Cardio',
  running: 'Corrida',
  sport: 'Esporte',
  mobility: 'Mobilidade',
  other: 'Outro',
};

export type WorkoutPhotoSource = 'camera' | 'gallery';
export type BodyPoseTag = 'front' | 'side' | 'back' | 'other';

export const BODY_POSE_LABELS: Record<BodyPoseTag, string> = {
  front: 'Frente',
  side: 'Lado',
  back: 'Costas',
  other: 'Outro',
};

export type ExerciseMediaType = 'image' | 'gif' | 'video';
export type ThemeMode = 'system' | 'light' | 'dark';
export type CheckinSyncStatus = 'PENDING' | 'SYNCED' | 'FAILED';
export type GroupRole = 'owner' | 'admin' | 'member';
export type ChallengeCountMode = 'unique_days' | 'total_checkins';
export type MeetupRsvpStatus = 'pending' | 'going' | 'declined';
export type WorkoutOverrideStatus = 'planned' | 'rest' | 'skipped';

export type GroupIconKey =
  | 'avocado'
  | 'fitness'
  | 'water'
  | 'fire'
  | 'trophy'
  | 'salad'
  | 'run'
  | 'heart';

export const GROUP_ICON_OPTIONS: Array<{ key: GroupIconKey; label: string; emoji: string }> = [
  { key: 'avocado', label: 'Abacate', emoji: '🥑' },
  { key: 'fitness', label: 'Treino', emoji: '🏋️' },
  { key: 'water', label: 'Hidratação', emoji: '💧' },
  { key: 'fire', label: 'Foco', emoji: '🔥' },
  { key: 'trophy', label: 'Desafio', emoji: '🏆' },
  { key: 'salad', label: 'Nutrição', emoji: '🥗' },
  { key: 'run', label: 'Corrida', emoji: '🏃' },
  { key: 'heart', label: 'Saúde', emoji: '❤️' },
];

export interface ExerciseRecord {
  id: string;
  slug: string;
  name: string;
  primaryMuscle: MuscleGroup;
  secondaryMuscles: MuscleGroup[];
  equipment: string;
  trackingType: TrackingType;
  illustrationKey: string;
  viewPairType: ViewPairType;
  instructionsText: string;
  commonMistakesText: string;
  defaultRestSec: number;
  externalVideoUrl: string | null;
  notes: string;
  isCustom: boolean;
  isFavorite: boolean;
  isArchived: boolean;
  updatedAtEpochMs: number;
}

export interface ExerciseMediaRecord {
  id: string;
  exerciseId: string;
  mediaType: ExerciseMediaType;
  relativePath: string;
  fileSizeBytes: number;
  createdAtEpochMs: number;
}

export interface WorkoutTemplateRecord {
  id: string;
  name: string;
  description: string;
  defaultCategory: WorkoutCategory;
  sortOrder: number;
  updatedAtEpochMs: number;
}

export interface TemplateExerciseRecord {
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

export interface WorkoutSessionRecord {
  id: string;
  templateId: string | null;
  title: string;
  category: WorkoutCategory;
  startedAtEpochMs: number;
  finishedAtEpochMs: number | null;
  durationSec: number;
  notes: string;
  linkedCheckinId: string | null;
  checkinLocalPhotoPath: string | null;
  updatedAtEpochMs: number;
}

export interface SessionExerciseRecord {
  id: string;
  sessionId: string;
  exerciseId: string | null;
  exerciseNameSnapshot: string;
  trackingTypeSnapshot: TrackingType;
  muscleGroupSnapshot: MuscleGroup;
  orderIndex: number;
  supersetGroupId: string | null;
  restSec: number;
  notes: string;
}

export interface SessionSetRecord {
  id: string;
  sessionExerciseId: string;
  orderIndex: number;
  setType: SetType;
  weightKg: number | null;
  reps: number | null;
  durationSec: number | null;
  distanceKm: number | null;
  effortType: EffortType | null;
  effortValue: number | null;
  isCompleted: boolean;
  completedAtEpochMs: number | null;
}

export interface BodyMeasurementRecord {
  id: string;
  measuredDate: string; // YYYY-MM-DD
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

export interface ProgressPhotoRecord {
  id: string;
  takenDate: string; // YYYY-MM-DD
  poseTag: BodyPoseTag;
  relativePath: string;
  notes: string;
  createdAtEpochMs: number;
}

export interface PendingCheckinRecord {
  checkinId: string;
  sessionId: string;
  userId: string;
  workoutDate: string; // YYYY-MM-DD
  category: WorkoutCategory;
  durationMin: number | null;
  caption: string;
  localPhotoPath: string;
  photoSource: WorkoutPhotoSource;
  exifTakenAtIso: string | null;
  isRetroactive: boolean;
  groupIdsCsv: string;
  includeExercises: boolean;
  includeLoads: boolean;
  workoutDetailsJson: string | null;
  syncStatus: CheckinSyncStatus;
  attemptCount: number;
  lastError: string | null;
  queuedAtEpochMs: number;
}

export interface MediaBlobRecord {
  relativePath: string;
  sha256: string;
  mimeType: string;
  sizeBytes: number;
  blob: Blob;
  createdAtEpochMs: number;
}

export interface AppPreferencesRecord {
  id: 'default';
  themeMode: ThemeMode;
  defaultRestSec: number;
  autoStartRestTimer: boolean;
  restSoundEnabled: boolean;
  restVibrationEnabled: boolean;
  showRpeColumnDefault: boolean;
  keepScreenOnDuringWorkout: boolean;
  quickWeightStepKg: number;
  includeVideosInCloudBackup: boolean;
  autoBackupWifiEnabled: boolean;
  backupWorkoutsEnabled: boolean;
  backupCheckinsEnabled: boolean;
  backupBodyEvolutionEnabled: boolean;
  weeklyWorkoutGoal: number;
  lastSyncedManifestSha256: string | null;
  lastSyncedAtIso: string | null;
  lastSyncedRemoteUpdatedAtIso: string | null;
}

export interface AuthSessionRecord {
  id: 'active';
  accessToken: string;
  refreshToken: string;
  expiresAtEpochSec: number;
  userId: string;
  email: string;
  displayName: string;
}

export interface ActiveTimerStateRecord {
  id: 'active';
  restEndsAtEpochMs: number | null;
  totalDurationSec: number;
  label: string;
}

export const DEFAULT_PREFERENCES: AppPreferencesRecord = {
  id: 'default',
  themeMode: 'system',
  defaultRestSec: 90,
  autoStartRestTimer: true,
  restSoundEnabled: true,
  restVibrationEnabled: true,
  showRpeColumnDefault: false,
  keepScreenOnDuringWorkout: true,
  quickWeightStepKg: 2.5,
  includeVideosInCloudBackup: true,
  autoBackupWifiEnabled: true,
  backupWorkoutsEnabled: true,
  backupCheckinsEnabled: true,
  backupBodyEvolutionEnabled: true,
  weeklyWorkoutGoal: 4,
  lastSyncedManifestSha256: null,
  lastSyncedAtIso: null,
  lastSyncedRemoteUpdatedAtIso: null,
};

export interface PersonalRecordSummary {
  exerciseKey: string;
  exerciseName: string;
  bestWeightKg: number;
  bestReps: number;
  estimated1RmKg: number;
  achievedAtEpochMs: number;
}
