package com.abacatudo.fit.ui.illustration

import com.abacatudo.fit.domain.model.Exercise
import com.abacatudo.fit.domain.model.MuscleGroup
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

enum class Exercise3DCameraPreset(val rawValue: String, val labelPtBr: String) {
    ISO("iso", "3/4"),
    SIDE("side", "Lateral"),
    FRONT("front", "Frontal"),
    TOP("top", "Superior"),
}

enum class Exercise3DSpeed(val multiplier: Float, val labelPtBr: String) {
    SLOW(0.5f, "0,5x"),
    NORMAL(1.0f, "1x"),
}

@Serializable
data class Exercise3DPayload(
    val illustrationKey: String,
    val primaryMuscle: String,
    val secondaryMuscles: List<String>,
    val exerciseName: String,
    val equipmentText: String,
    val exerciseSlug: String = "",
)

@Serializable
data class Exercise3DThemePayload(
    val isDark: Boolean,
    val backgroundHex: String,
    val floorHex: String,
    val accentHex: String,
)

object Exercise3DRegistry {

    private val json = Json { encodeDefaults = true }

    val SUPPORTED_3D_KEYS: Set<String> = setOf(
        // Cardio
        "treadmill", "stationary_bike", "elliptical", "stair_climber", "rowing_erg", "jump_rope",
        // Mobilidade & Alongamento
        "cat_cow", "thoracic_rotation", "shoulder_dislocate", "chest_wall_stretch",
        "lat_bench_stretch", "hip_90_90", "hip_flexor_stretch", "frog_stretch",
        "deep_squat_hold", "worlds_greatest", "hamstring_stretch", "pigeon_stretch",
        "quad_stretch", "ankle_wall_mob", "calf_stretch", "child_pose",
        "sleeper_stretch", "forearm_stretch",
        // Pernas & Glúteos
        "squat", "leg_press", "leg_extension", "lunge", "bulgarian_squat",
        "rdl", "leg_curl_lying", "leg_curl_seated", "hip_thrust",
        "glute_kickback", "abductor_machine", "calf_standing", "calf_seated",
        // Core
        "crunch", "leg_raise", "cable_crunch", "hanging_leg_raise",
        "ab_wheel", "plank", "side_plank", "pallof_press",
        // Peito
        "bench_press_flat", "bench_press_incline", "bench_press_decline",
        "chest_press_machine", "chest_fly", "cable_crossover", "pushup",
        // Costas
        "lat_pulldown", "pullup", "bent_over_row", "one_arm_row",
        "seated_cable_row", "straight_arm_pulldown", "face_pull", "deadlift", "back_extension",
        // Ombros
        "overhead_press", "lateral_raise", "front_raise", "reverse_fly", "shrug",
        // Bíceps & Antebraço
        "biceps_curl", "hammer_curl", "preacher_curl", "incline_curl", "wrist_curl", "farmers_walk",
        // Tríceps
        "triceps_pushdown", "skullcrusher", "overhead_triceps", "dips", "triceps_kickback",
    )

    private val fallbackByMuscle: Map<MuscleGroup, String> = mapOf(
        MuscleGroup.CHEST to "bench_press_flat",
        MuscleGroup.BACK to "bent_over_row",
        MuscleGroup.SHOULDERS to "overhead_press",
        MuscleGroup.BICEPS to "biceps_curl",
        MuscleGroup.FOREARMS to "wrist_curl",
        MuscleGroup.TRICEPS to "triceps_pushdown",
        MuscleGroup.QUADS to "squat",
        MuscleGroup.POSTERIOR_GLUTES to "rdl",
        MuscleGroup.CALVES to "calf_standing",
        MuscleGroup.CORE to "plank",
        MuscleGroup.CARDIO to "treadmill",
        MuscleGroup.MOBILITY to "cat_cow",
    )

    fun resolveKeyOrFallback(illustrationKey: String, primaryMuscle: MuscleGroup): String {
        val clean = illustrationKey.trim().lowercase()
        return if (clean in SUPPORTED_3D_KEYS) {
            clean
        } else {
            fallbackByMuscle[primaryMuscle] ?: "squat"
        }
    }

    fun buildPayload(exercise: Exercise): Exercise3DPayload = Exercise3DPayload(
        illustrationKey = resolveKeyOrFallback(exercise.illustrationKey, exercise.primaryMuscle),
        primaryMuscle = exercise.primaryMuscle.rawValue,
        secondaryMuscles = exercise.secondaryMuscles.map { it.rawValue },
        exerciseName = exercise.name,
        equipmentText = exercise.equipment,
        exerciseSlug = exercise.slug,
    )

    fun buildPayloadJson(exercise: Exercise): String =
        json.encodeToString(Exercise3DPayload.serializer(), buildPayload(exercise))

    fun buildThemeJson(
        isDark: Boolean,
        backgroundHex: String,
        floorHex: String,
        accentHex: String,
    ): String = json.encodeToString(
        Exercise3DThemePayload.serializer(),
        Exercise3DThemePayload(
            isDark = isDark,
            backgroundHex = backgroundHex,
            floorHex = floorHex,
            accentHex = accentHex,
        ),
    )

    fun clampPhase(phase: Float): Float {
        if (!phase.isFinite()) return 0f
        return phase.coerceIn(0f, 1f)
    }
}
