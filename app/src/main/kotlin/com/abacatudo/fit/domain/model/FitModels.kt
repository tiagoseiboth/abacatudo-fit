package com.abacatudo.fit.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.DayOfWeek

enum class MuscleGroup(val rawValue: String, val labelPtBr: String) {
    CHEST("chest", "Peito"),
    BACK("back", "Costas"),
    SHOULDERS("shoulders", "Ombros"),
    BICEPS("biceps", "Bíceps"),
    FOREARMS("forearms", "Antebraço"),
    TRICEPS("triceps", "Tríceps"),
    QUADS("quads", "Quadríceps"),
    POSTERIOR_GLUTES("posterior_glutes", "Posterior e Glúteos"),
    CALVES("calves", "Panturrilha"),
    CORE("core", "Abdômen e Core"),
    CARDIO("cardio", "Cardio"),
    MOBILITY("mobility", "Alongamento & Mobilidade");

    companion object {
        fun fromRaw(raw: String?): MuscleGroup =
            entries.firstOrNull { it.rawValue.equals(raw?.trim(), ignoreCase = true) } ?: CHEST
    }
}

enum class TrackingType(val rawValue: String, val labelPtBr: String) {
    WEIGHT_REPS("weight_reps", "Carga e Repetições"),
    BODYWEIGHT_REPS("bodyweight_reps", "Peso Corporal e Reps"),
    DURATION_ONLY("duration_only", "Tempo / Isometria"),
    DURATION_DISTANCE("duration_distance", "Tempo e Distância");

    companion object {
        fun fromRaw(raw: String?): TrackingType =
            entries.firstOrNull { it.rawValue.equals(raw?.trim(), ignoreCase = true) } ?: WEIGHT_REPS
    }
}

enum class SetType(val rawValue: String, val shortCode: String, val labelPtBr: String) {
    WARMUP("warmup", "Aq", "Aquecimento"),
    WORKING("working", "S", "Trabalho"),
    FAILURE("failure", "F", "Até a falha"),
    DROPSET("dropset", "D", "Drop-set");

    fun next(): SetType = when (this) {
        WORKING -> WARMUP
        WARMUP -> FAILURE
        FAILURE -> DROPSET
        DROPSET -> WORKING
    }

    companion object {
        fun fromRaw(raw: String?): SetType =
            entries.firstOrNull { it.rawValue.equals(raw?.trim(), ignoreCase = true) } ?: WORKING
    }
}

enum class EffortType(val rawValue: String, val labelPtBr: String) {
    RPE("rpe", "RPE"),
    RIR("rir", "RIR");

    companion object {
        fun fromRaw(raw: String?): EffortType? =
            entries.firstOrNull { it.rawValue.equals(raw?.trim(), ignoreCase = true) }
    }
}

enum class ViewPairType(val rawValue: String, val secondViewLabel: String) {
    LATERAL_TOP("lateral_top", "Superior"),
    LATERAL_FRONT("lateral_front", "Frontal");

    companion object {
        fun fromRaw(raw: String?): ViewPairType =
            entries.firstOrNull { it.rawValue.equals(raw?.trim(), ignoreCase = true) } ?: LATERAL_FRONT
    }
}

enum class WorkoutCategory(val rawValue: String, val labelPtBr: String) {
    STRENGTH("strength", "Musculação"),
    CARDIO("cardio", "Cardio"),
    RUNNING("running", "Corrida"),
    SPORT("sport", "Esporte"),
    MOBILITY("mobility", "Mobilidade"),
    OTHER("other", "Outro");

    companion object {
        fun fromRaw(raw: String?): WorkoutCategory =
            entries.firstOrNull { it.rawValue.equals(raw?.trim(), ignoreCase = true) } ?: STRENGTH
    }
}

enum class WorkoutPhotoSource(val rawValue: String, val labelPtBr: String) {
    CAMERA("camera", "Câmera"),
    GALLERY("gallery", "Galeria");

    companion object {
        fun fromRaw(raw: String?): WorkoutPhotoSource =
            entries.firstOrNull { it.rawValue.equals(raw?.trim(), ignoreCase = true) } ?: CAMERA
    }
}

enum class WorkoutBadge(val labelPtBr: String) {
    LIVE("Ao vivo"),
    GALLERY("Galeria"),
    RETROACTIVE("Retroativo"),
    EXIF_OTHER_DAY("Foto de outra data"),
}

enum class BodyPoseTag(val rawValue: String, val labelPtBr: String) {
    FRONT("front", "Frente"),
    SIDE("side", "Lado"),
    BACK("back", "Costas"),
    OTHER("other", "Outro");

    companion object {
        fun fromRaw(raw: String?): BodyPoseTag =
            entries.firstOrNull { it.rawValue.equals(raw?.trim(), ignoreCase = true) } ?: FRONT
    }
}

enum class ExerciseMediaType(val rawValue: String, val labelPtBr: String) {
    IMAGE("image", "Foto"),
    GIF("gif", "GIF"),
    VIDEO("video", "Vídeo");

    companion object {
        fun fromRaw(raw: String?): ExerciseMediaType =
            entries.firstOrNull { it.rawValue.equals(raw?.trim(), ignoreCase = true) } ?: IMAGE
    }
}

enum class ThemeMode(val rawValue: String, val labelPtBr: String) {
    SYSTEM("system", "Sistema"),
    LIGHT("light", "Claro"),
    DARK("dark", "Escuro");

    companion object {
        fun fromRaw(raw: String?): ThemeMode =
            entries.firstOrNull { it.rawValue.equals(raw?.trim(), ignoreCase = true) } ?: SYSTEM
    }
}

enum class CheckinSyncStatus(val rawValue: String, val labelPtBr: String) {
    PENDING("PENDING", "Aguardando envio"),
    SYNCED("SYNCED", "Publicado"),
    FAILED("FAILED", "Erro no envio");

    companion object {
        fun fromRaw(raw: String?): CheckinSyncStatus =
            entries.firstOrNull { it.rawValue.equals(raw?.trim(), ignoreCase = true) } ?: PENDING
    }
}

data class Exercise(
    val id: String,
    val slug: String,
    val name: String,
    val primaryMuscle: MuscleGroup,
    val secondaryMuscles: List<MuscleGroup> = emptyList(),
    val equipment: String,
    val trackingType: TrackingType,
    val illustrationKey: String,
    val viewPairType: ViewPairType,
    val instructionsText: String,
    val commonMistakesText: String = "",
    val defaultRestSec: Int = 90,
    val externalVideoUrl: String? = null,
    val notes: String = "",
    val isCustom: Boolean = false,
    val isArchived: Boolean = false,
    val updatedAtEpochMs: Long = 0L,
    val isFavorite: Boolean = false,
)

data class ExerciseMedia(
    val id: String,
    val exerciseId: String,
    val mediaType: ExerciseMediaType,
    val relativePath: String,
    val fileSizeBytes: Long,
    val createdAtEpochMs: Long,
)

data class TemplateExerciseItem(
    val id: String,
    val templateId: String,
    val exerciseId: String,
    val orderIndex: Int,
    val supersetGroupId: String? = null,
    val targetSetsCount: Int = 3,
    val targetRepsLabel: String = "8-12",
    val targetDurationSec: Int? = null,
    val restSec: Int = 90,
    val notes: String = "",
)

data class WorkoutTemplate(
    val id: String,
    val name: String,
    val description: String = "",
    val defaultCategory: WorkoutCategory = WorkoutCategory.STRENGTH,
    val sortOrder: Int = 0,
    val updatedAtEpochMs: Long = 0L,
    val exercises: List<TemplateExerciseItem> = emptyList(),
)

data class SessionSet(
    val id: String,
    val sessionExerciseId: String,
    val orderIndex: Int,
    val setType: SetType = SetType.WORKING,
    val weightKg: Double? = null,
    val reps: Int? = null,
    val durationSec: Int? = null,
    val distanceKm: Double? = null,
    val effortType: EffortType? = null,
    val effortValue: Double? = null,
    val isCompleted: Boolean = false,
    val completedAtEpochMs: Long? = null,
)

data class SessionExercise(
    val id: String,
    val sessionId: String,
    val exerciseId: String? = null,
    val exerciseNameSnapshot: String,
    val trackingTypeSnapshot: TrackingType = TrackingType.WEIGHT_REPS,
    val muscleGroupSnapshot: MuscleGroup = MuscleGroup.CHEST,
    val orderIndex: Int,
    val supersetGroupId: String? = null,
    val restSec: Int = 90,
    val notes: String = "",
    val sets: List<SessionSet> = emptyList(),
)

data class WorkoutSession(
    val id: String,
    val templateId: String? = null,
    val title: String,
    val category: WorkoutCategory = WorkoutCategory.STRENGTH,
    val startedAtEpochMs: Long,
    val finishedAtEpochMs: Long? = null,
    val durationSec: Int = 0,
    val notes: String = "",
    val linkedCheckinId: String? = null,
    val checkinLocalPhotoPath: String? = null,
    val updatedAtEpochMs: Long = 0L,
    val exercises: List<SessionExercise> = emptyList(),
)

data class BodyMeasurement(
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

data class ProgressPhoto(
    val id: String,
    val takenDate: String,
    val poseTag: BodyPoseTag,
    val relativePath: String,
    val notes: String = "",
    val createdAtEpochMs: Long = 0L,
)

data class AbacatudoGroup(
    val id: String,
    val name: String,
    val iconKey: String = "fitness",
    val memberCount: Int = 1,
)

data class PendingCheckinUpload(
    val checkinId: String,
    val sessionId: String,
    val userId: String,
    val workoutDate: String,
    val category: WorkoutCategory,
    val durationMin: Int?,
    val caption: String,
    val localPhotoPath: String,
    val photoSource: WorkoutPhotoSource,
    val exifTakenAtIso: String?,
    val isRetroactive: Boolean,
    val groupIds: List<String>,
    val includeExercises: Boolean,
    val includeLoads: Boolean,
    val workoutDetailsJson: String?,
    val syncStatus: CheckinSyncStatus = CheckinSyncStatus.PENDING,
    val attemptCount: Int = 0,
    val lastError: String? = null,
    val queuedAtEpochMs: Long = 0L,
)

data class ExerciseLastReference(
    val setSummary: String,
    val weightKg: Double? = null,
    val reps: Int? = null,
    val durationSec: Int? = null,
    val distanceKm: Double? = null,
)

data class ExercisePrSummary(
    val exerciseId: String,
    val exerciseName: String,
    val maxWeightKg: Double? = null,
    val bestEstimated1RmKg: Double? = null,
    val maxReps: Int? = null,
    val maxDurationSec: Int? = null,
    val maxDistanceKm: Double? = null,
    val bestSetVolumeKg: Double? = null,
    val totalSessionsCount: Int = 0,
)

data class ExerciseProgressPoint(
    val dateEpochMs: Long,
    val maxWeightKg: Double,
    val estimated1RmKg: Double,
    val totalVolumeKg: Double,
)

/** Contrato compartilhado byte-a-byte com o Abacatudo Receitas e RPC create_workout_checkin. */
@Serializable
data class SharedWorkoutSetDetail(
    @SerialName("set_type") val setType: String = "working",
    @SerialName("weight_kg") val weightKg: Double? = null,
    val reps: Int? = null,
    @SerialName("duration_sec") val durationSec: Int? = null,
    @SerialName("distance_km") val distanceKm: Double? = null,
    @SerialName("effort_type") val effortType: String? = null,
    @SerialName("effort_value") val effortValue: Double? = null,
)

@Serializable
data class SharedWorkoutExerciseDetail(
    val name: String,
    @SerialName("muscle_group") val muscleGroup: String = "",
    @SerialName("tracking_type") val trackingType: String = "weight_reps",
    @SerialName("superset_group") val supersetGroup: String? = null,
    val notes: String = "",
    val sets: List<SharedWorkoutSetDetail> = emptyList(),
)

@Serializable
data class SharedWorkoutDetails(
    @SerialName("schema_version") val schemaVersion: Int = 1,
    @SerialName("source_app") val sourceApp: String = "abacatudo_fit",
    val title: String = "Treino",
    @SerialName("total_sets") val totalSets: Int = 0,
    @SerialName("total_volume_kg") val totalVolumeKg: Double? = null,
    @SerialName("hide_loads") val hideLoads: Boolean = false,
    val notes: String = "",
    val exercises: List<SharedWorkoutExerciseDetail> = emptyList(),
)

fun isoWeekdayShortPtBr(isoWeekday: Int): String = when (isoWeekday) {
    DayOfWeek.MONDAY.value -> "Seg"
    DayOfWeek.TUESDAY.value -> "Ter"
    DayOfWeek.WEDNESDAY.value -> "Qua"
    DayOfWeek.THURSDAY.value -> "Qui"
    DayOfWeek.FRIDAY.value -> "Sex"
    DayOfWeek.SATURDAY.value -> "Sáb"
    DayOfWeek.SUNDAY.value -> "Dom"
    else -> ""
}
