package com.abacatudo.fit.data.transfer

import com.abacatudo.fit.data.local.BodyMeasurementEntity
import com.abacatudo.fit.data.local.ExerciseEntity
import com.abacatudo.fit.data.local.ExerciseMediaEntity
import com.abacatudo.fit.data.local.PendingCheckinUploadEntity
import com.abacatudo.fit.data.local.ProgressPhotoEntity
import com.abacatudo.fit.data.local.SessionExerciseEntity
import com.abacatudo.fit.data.local.SessionSetEntity
import com.abacatudo.fit.data.local.TemplateExerciseEntity
import com.abacatudo.fit.data.local.WorkoutSessionEntity
import com.abacatudo.fit.data.local.WorkoutTemplateEntity
import com.abacatudo.fit.domain.model.ThemeMode
import kotlinx.serialization.Serializable

@Serializable
data class BackupMediaFileEntry(
    val relativePath: String,
    val sha256: String,
    val sizeBytes: Long,
    val contentType: String,
)

@Serializable
data class BackupManifestDto(
    val schemaVersion: Int = 1,
    val appId: String = "com.abacatudo.fit",
    val exportedAtIso: String,
    val appVersionName: String,
    val sessionsCount: Int,
    val templatesCount: Int,
    val exercisesCount: Int,
    val progressPhotosCount: Int,
    val checkinPhotosCount: Int,
    val dataJsonSha256: String,
    val totalMediaBytes: Long,
    val mediaFiles: List<BackupMediaFileEntry> = emptyList(),
    val includesWorkouts: Boolean = true,
    val includesCheckins: Boolean = true,
    val includesBodyEvolution: Boolean = true,
)

@Serializable
data class BackupPreferencesDto(
    val themeMode: String = ThemeMode.SYSTEM.rawValue,
    val defaultRestSec: Int = 90,
    val autoStartRestTimer: Boolean = true,
    val restSoundEnabled: Boolean = true,
    val restVibrationEnabled: Boolean = true,
    val showRpeColumnDefault: Boolean = false,
    val includeVideosInCloudBackup: Boolean = true,
    val autoBackupWifiEnabled: Boolean = true,
    val backupWorkoutsEnabled: Boolean = true,
    val backupCheckinsEnabled: Boolean = true,
    val backupBodyEvolutionEnabled: Boolean = true,
    val weeklyWorkoutGoal: Int = 4,
    val keepScreenOnDuringWorkout: Boolean = true,
    val quickWeightStepKg: Double = 2.5,
)

@Serializable
data class BackupExerciseDto(
    val id: String,
    val slug: String,
    val name: String,
    val primaryMuscle: String,
    val secondaryMusclesCsv: String,
    val equipment: String,
    val trackingType: String,
    val illustrationKey: String,
    val viewPairType: String,
    val instructionsText: String,
    val commonMistakesText: String,
    val defaultRestSec: Int,
    val externalVideoUrl: String? = null,
    val notes: String = "",
    val isCustom: Int = 0,
    val isArchived: Int = 0,
    val updatedAtEpochMs: Long = 0L,
    val isFavorite: Int = 0,
)

@Serializable
data class BackupExerciseMediaDto(
    val id: String,
    val exerciseId: String,
    val mediaType: String,
    val relativePath: String,
    val fileSizeBytes: Long,
    val createdAtEpochMs: Long,
)

@Serializable
data class BackupTemplateDto(
    val id: String,
    val name: String,
    val description: String = "",
    val defaultCategory: String,
    val sortOrder: Int = 0,
    val updatedAtEpochMs: Long = 0L,
)

@Serializable
data class BackupTemplateExerciseDto(
    val id: String,
    val templateId: String,
    val exerciseId: String,
    val orderIndex: Int,
    val supersetGroupId: String? = null,
    val targetSetsCount: Int,
    val targetRepsLabel: String,
    val targetDurationSec: Int? = null,
    val restSec: Int,
    val notes: String = "",
)

@Serializable
data class BackupSessionDto(
    val id: String,
    val templateId: String? = null,
    val title: String,
    val category: String,
    val startedAtEpochMs: Long,
    val finishedAtEpochMs: Long? = null,
    val durationSec: Int = 0,
    val notes: String = "",
    val linkedCheckinId: String? = null,
    val checkinLocalPhotoPath: String? = null,
    val updatedAtEpochMs: Long = 0L,
)

@Serializable
data class BackupSessionExerciseDto(
    val id: String,
    val sessionId: String,
    val exerciseId: String? = null,
    val exerciseNameSnapshot: String,
    val trackingTypeSnapshot: String,
    val muscleGroupSnapshot: String,
    val orderIndex: Int,
    val supersetGroupId: String? = null,
    val restSec: Int = 90,
    val notes: String = "",
)

@Serializable
data class BackupSessionSetDto(
    val id: String,
    val sessionExerciseId: String,
    val orderIndex: Int,
    val setType: String,
    val weightKg: Double? = null,
    val reps: Int? = null,
    val durationSec: Int? = null,
    val distanceKm: Double? = null,
    val effortType: String? = null,
    val effortValue: Double? = null,
    val isCompleted: Int = 0,
    val completedAtEpochMs: Long? = null,
)

@Serializable
data class BackupBodyMeasurementDto(
    val id: String,
    val measuredDate: String,
    val weightKg: Double? = null,
    val bodyFatPercent: Double? = null,
    val chestCm: Double? = null,
    val waistCm: Double? = null,
    val hipCm: Double? = null,
    val armCm: Double? = null,
    val thighCm: Double? = null,
    val calfCm: Double? = null,
    val notes: String = "",
    val updatedAtEpochMs: Long = 0L,
)

@Serializable
data class BackupProgressPhotoDto(
    val id: String,
    val takenDate: String,
    val poseTag: String,
    val relativePath: String,
    val notes: String = "",
    val createdAtEpochMs: Long = 0L,
)

@Serializable
data class BackupPendingCheckinDto(
    val checkinId: String,
    val sessionId: String,
    val userId: String,
    val workoutDate: String,
    val category: String,
    val durationMin: Int? = null,
    val caption: String,
    val localPhotoPath: String,
    val photoSource: String,
    val exifTakenAtIso: String? = null,
    val isRetroactive: Int = 0,
    val groupIdsCsv: String,
    val includeExercises: Int = 1,
    val includeLoads: Int = 1,
    val workoutDetailsJson: String? = null,
    val syncStatus: String,
    val attemptCount: Int = 0,
    val lastError: String? = null,
    val queuedAtEpochMs: Long = 0L,
)

/** Payload completo do usuário — NÃO armazena tokens de autenticação nem caches de grupos. */
@Serializable
data class BackupDataPayloadDto(
    val schemaVersion: Int = 1,
    val preferences: BackupPreferencesDto = BackupPreferencesDto(),
    val exercises: List<BackupExerciseDto> = emptyList(),
    val exerciseMedia: List<BackupExerciseMediaDto> = emptyList(),
    val templates: List<BackupTemplateDto> = emptyList(),
    val templateExercises: List<BackupTemplateExerciseDto> = emptyList(),
    val sessions: List<BackupSessionDto> = emptyList(),
    val sessionExercises: List<BackupSessionExerciseDto> = emptyList(),
    val sessionSets: List<BackupSessionSetDto> = emptyList(),
    val bodyMeasurements: List<BackupBodyMeasurementDto> = emptyList(),
    val progressPhotos: List<BackupProgressPhotoDto> = emptyList(),
    val pendingCheckins: List<BackupPendingCheckinDto> = emptyList(),
)

internal fun ExerciseEntity.toBackupDto() = BackupExerciseDto(
    id, slug, name, primaryMuscle, secondaryMusclesCsv, equipment, trackingType,
    illustrationKey, viewPairType, instructionsText, commonMistakesText, defaultRestSec,
    externalVideoUrl, notes, isCustom, isArchived, updatedAtEpochMs, isFavorite,
)

internal fun BackupExerciseDto.toEntity() = ExerciseEntity(
    id, slug, name, primaryMuscle, secondaryMusclesCsv, equipment, trackingType,
    illustrationKey, viewPairType, instructionsText, commonMistakesText, defaultRestSec,
    externalVideoUrl, notes, isCustom, isArchived, updatedAtEpochMs, isFavorite,
)

internal fun ExerciseMediaEntity.toBackupDto() =
    BackupExerciseMediaDto(id, exerciseId, mediaType, relativePath, fileSizeBytes, createdAtEpochMs)

internal fun BackupExerciseMediaDto.toEntity() =
    ExerciseMediaEntity(id, exerciseId, mediaType, relativePath, fileSizeBytes, createdAtEpochMs)

internal fun WorkoutTemplateEntity.toBackupDto() =
    BackupTemplateDto(id, name, description, defaultCategory, sortOrder, updatedAtEpochMs)

internal fun BackupTemplateDto.toEntity() =
    WorkoutTemplateEntity(id, name, description, defaultCategory, sortOrder, updatedAtEpochMs)

internal fun TemplateExerciseEntity.toBackupDto() = BackupTemplateExerciseDto(
    id, templateId, exerciseId, orderIndex, supersetGroupId, targetSetsCount,
    targetRepsLabel, targetDurationSec, restSec, notes,
)

internal fun BackupTemplateExerciseDto.toEntity() = TemplateExerciseEntity(
    id, templateId, exerciseId, orderIndex, supersetGroupId, targetSetsCount,
    targetRepsLabel, targetDurationSec, restSec, notes,
)

internal fun WorkoutSessionEntity.toBackupDto() = BackupSessionDto(
    id, templateId, title, category, startedAtEpochMs, finishedAtEpochMs, durationSec,
    notes, linkedCheckinId, checkinLocalPhotoPath, updatedAtEpochMs,
)

internal fun BackupSessionDto.toEntity(resolvedCheckinPhotoPath: String? = checkinLocalPhotoPath) = WorkoutSessionEntity(
    id, templateId, title, category, startedAtEpochMs, finishedAtEpochMs, durationSec,
    notes, linkedCheckinId, resolvedCheckinPhotoPath, updatedAtEpochMs,
)

internal fun SessionExerciseEntity.toBackupDto() = BackupSessionExerciseDto(
    id, sessionId, exerciseId, exerciseNameSnapshot, trackingTypeSnapshot, muscleGroupSnapshot,
    orderIndex, supersetGroupId, restSec, notes,
)

internal fun BackupSessionExerciseDto.toEntity() = SessionExerciseEntity(
    id, sessionId, exerciseId, exerciseNameSnapshot, trackingTypeSnapshot, muscleGroupSnapshot,
    orderIndex, supersetGroupId, restSec, notes,
)

internal fun SessionSetEntity.toBackupDto() = BackupSessionSetDto(
    id, sessionExerciseId, orderIndex, setType, weightKg, reps, durationSec, distanceKm,
    effortType, effortValue, isCompleted, completedAtEpochMs,
)

internal fun BackupSessionSetDto.toEntity() = SessionSetEntity(
    id, sessionExerciseId, orderIndex, setType, weightKg, reps, durationSec, distanceKm,
    effortType, effortValue, isCompleted, completedAtEpochMs,
)

internal fun BodyMeasurementEntity.toBackupDto() = BackupBodyMeasurementDto(
    id, measuredDate, weightKg, bodyFatPercent, chestCm, waistCm, hipCm,
    armCm, thighCm, calfCm, notes, updatedAtEpochMs,
)

internal fun BackupBodyMeasurementDto.toEntity() = BodyMeasurementEntity(
    id, measuredDate, weightKg, bodyFatPercent, chestCm, waistCm, hipCm,
    armCm, thighCm, calfCm, notes, updatedAtEpochMs,
)

internal fun ProgressPhotoEntity.toBackupDto() =
    BackupProgressPhotoDto(id, takenDate, poseTag, relativePath, notes, createdAtEpochMs)

internal fun BackupProgressPhotoDto.toEntity() =
    ProgressPhotoEntity(id, takenDate, poseTag, relativePath, notes, createdAtEpochMs)

internal fun PendingCheckinUploadEntity.toBackupDto() = BackupPendingCheckinDto(
    checkinId, sessionId, userId, workoutDate, category, durationMin, caption,
    localPhotoPath, photoSource, exifTakenAtIso, isRetroactive, groupIdsCsv,
    includeExercises, includeLoads, workoutDetailsJson, syncStatus, attemptCount,
    lastError, queuedAtEpochMs,
)

internal fun BackupPendingCheckinDto.toEntity(resolvedPhotoPath: String = localPhotoPath) = PendingCheckinUploadEntity(
    checkinId, sessionId, userId, workoutDate, category, durationMin, caption,
    resolvedPhotoPath, photoSource, exifTakenAtIso, isRetroactive, groupIdsCsv,
    includeExercises, includeLoads, workoutDetailsJson, syncStatus, attemptCount,
    lastError, queuedAtEpochMs,
)
