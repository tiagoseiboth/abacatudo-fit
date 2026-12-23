package com.abacatudo.fit.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "exercises",
    indices = [
        Index(value = ["slug"], unique = true),
        Index(value = ["primaryMuscle"]),
    ],
)
data class ExerciseEntity(
    @PrimaryKey val id: String,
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
    val externalVideoUrl: String?,
    val notes: String,
    val isCustom: Int,
    val isArchived: Int,
    val updatedAtEpochMs: Long,
    val isFavorite: Int = 0,
)

@Entity(
    tableName = "exercise_media",
    foreignKeys = [
        ForeignKey(
            entity = ExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["exerciseId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["exerciseId"])],
)
data class ExerciseMediaEntity(
    @PrimaryKey val id: String,
    val exerciseId: String,
    val mediaType: String,
    val relativePath: String,
    val fileSizeBytes: Long,
    val createdAtEpochMs: Long,
)

@Entity(tableName = "workout_templates")
data class WorkoutTemplateEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val defaultCategory: String,
    val sortOrder: Int,
    val updatedAtEpochMs: Long,
)

@Entity(
    tableName = "template_exercises",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutTemplateEntity::class,
            parentColumns = ["id"],
            childColumns = ["templateId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["exerciseId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["templateId"]),
        Index(value = ["exerciseId"]),
    ],
)
data class TemplateExerciseEntity(
    @PrimaryKey val id: String,
    val templateId: String,
    val exerciseId: String,
    val orderIndex: Int,
    val supersetGroupId: String?,
    val targetSetsCount: Int,
    val targetRepsLabel: String,
    val targetDurationSec: Int?,
    val restSec: Int,
    val notes: String,
)

@Entity(
    tableName = "workout_sessions",
    indices = [
        Index(value = ["startedAtEpochMs"]),
        Index(value = ["finishedAtEpochMs"]),
    ],
)
data class WorkoutSessionEntity(
    @PrimaryKey val id: String,
    val templateId: String?,
    val title: String,
    val category: String,
    val startedAtEpochMs: Long,
    val finishedAtEpochMs: Long?,
    val durationSec: Int,
    val notes: String,
    val linkedCheckinId: String?,
    val checkinLocalPhotoPath: String?,
    val updatedAtEpochMs: Long,
)

@Entity(
    tableName = "session_exercises",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["exerciseId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(value = ["sessionId"]),
        Index(value = ["exerciseId"]),
    ],
)
data class SessionExerciseEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val exerciseId: String?,
    val exerciseNameSnapshot: String,
    val trackingTypeSnapshot: String,
    val muscleGroupSnapshot: String,
    val orderIndex: Int,
    val supersetGroupId: String?,
    val restSec: Int,
    val notes: String,
)

@Entity(
    tableName = "session_sets",
    foreignKeys = [
        ForeignKey(
            entity = SessionExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionExerciseId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["sessionExerciseId"])],
)
data class SessionSetEntity(
    @PrimaryKey val id: String,
    val sessionExerciseId: String,
    val orderIndex: Int,
    val setType: String,
    val weightKg: Double?,
    val reps: Int?,
    val durationSec: Int?,
    val distanceKm: Double?,
    val effortType: String?,
    val effortValue: Double?,
    val isCompleted: Int,
    val completedAtEpochMs: Long?,
)

@Entity(
    tableName = "body_measurements",
    indices = [Index(value = ["measuredDate"])],
)
data class BodyMeasurementEntity(
    @PrimaryKey val id: String,
    val measuredDate: String,
    val weightKg: Double?,
    val bodyFatPercent: Double?,
    val chestCm: Double?,
    val waistCm: Double?,
    val hipCm: Double?,
    val armCm: Double?,
    val thighCm: Double?,
    val calfCm: Double?,
    val notes: String,
    val updatedAtEpochMs: Long,
)

@Entity(
    tableName = "progress_photos",
    indices = [Index(value = ["takenDate"])],
)
data class ProgressPhotoEntity(
    @PrimaryKey val id: String,
    val takenDate: String,
    val poseTag: String,
    val relativePath: String,
    val notes: String,
    val createdAtEpochMs: Long,
)

@Entity(tableName = "cached_abacatudo_groups")
data class CachedAbacatudoGroupEntity(
    @PrimaryKey val groupId: String,
    val userId: String,
    val name: String,
    val iconKey: String,
    val memberCount: Int,
    val updatedAtEpochMs: Long,
)

@Entity(
    tableName = "pending_checkin_uploads",
    indices = [Index(value = ["queuedAtEpochMs"])],
)
data class PendingCheckinUploadEntity(
    @PrimaryKey val checkinId: String,
    val sessionId: String,
    val userId: String,
    val workoutDate: String,
    val category: String,
    val durationMin: Int?,
    val caption: String,
    val localPhotoPath: String,
    val photoSource: String,
    val exifTakenAtIso: String?,
    val isRetroactive: Int,
    val groupIdsCsv: String,
    val includeExercises: Int,
    val includeLoads: Int,
    val workoutDetailsJson: String?,
    val syncStatus: String,
    val attemptCount: Int,
    val lastError: String?,
    val queuedAtEpochMs: Long,
)
