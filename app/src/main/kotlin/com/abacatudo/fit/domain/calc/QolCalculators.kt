package com.abacatudo.fit.domain.calc

import com.abacatudo.fit.domain.model.Exercise
import com.abacatudo.fit.domain.model.MuscleGroup
import com.abacatudo.fit.domain.model.SessionSet
import com.abacatudo.fit.domain.model.SetType
import com.abacatudo.fit.domain.model.WorkoutSession
import com.abacatudo.fit.domain.model.WorkoutTemplate
import kotlin.math.roundToInt

data class WarmupSetTarget(
    val weightKg: Double,
    val reps: Int,
    val label: String,
)

data class LivePrCheckResult(
    val isWeightPr: Boolean,
    val is1RmPr: Boolean,
    val labelPtBr: String,
) {
    val isAnyPr: Boolean get() = isWeightPr || is1RmPr
}

data class MuscleWeeklyVolume(
    val muscle: MuscleGroup,
    val completedWorkingSets: Int,
)

/** Calculadores QoL espelhados com a PWA iOS (qolCalculators.ts). */
object QolCalculators {

    fun generateWarmupSets(workingWeightKg: Double, stepKg: Double = 2.5): List<WarmupSetTarget> {
        val safeStep = if (stepKg > 0.0) stepKg else 2.5
        fun roundToStep(value: Double): Double =
            ((value / safeStep).roundToInt() * safeStep).coerceAtLeast(0.0)

        if (workingWeightKg <= 0.0) {
            return listOf(
                WarmupSetTarget(0.0, 12, "Mobilidade / carga leve"),
                WarmupSetTarget(0.0, 8, "Ativação"),
            )
        }
        val specs = if (workingWeightKg >= 40.0) {
            listOf(
                Triple(0.4, 10, "40%"),
                Triple(0.6, 6, "60%"),
                Triple(0.8, 3, "80%"),
            )
        } else {
            listOf(
                Triple(0.5, 10, "50%"),
                Triple(0.75, 5, "75%"),
            )
        }
        return specs.map { (pct, reps, label) ->
            WarmupSetTarget(weightKg = roundToStep(workingWeightKg * pct), reps = reps, label = label)
        }
    }

    fun detectLivePr(
        finishedSessions: List<WorkoutSession>,
        exerciseId: String?,
        candidate: SessionSet,
    ): LivePrCheckResult {
        val empty = LivePrCheckResult(false, false, "")
        val exId = exerciseId ?: return empty
        if (candidate.setType == SetType.WARMUP) return empty
        val candW = candidate.weightKg?.takeIf { it > 0.0 } ?: return empty
        val candR = candidate.reps?.takeIf { it > 0 } ?: return empty

        var prevBestWeight = 0.0
        var prevBest1Rm = 0.0
        var hadPrior = false

        for (session in finishedSessions) {
            if (session.finishedAtEpochMs == null) continue
            for (ex in session.exercises) {
                if (ex.exerciseId != exId) continue
                for (st in ex.sets) {
                    if (st.id == candidate.id || !st.isCompleted || st.setType == SetType.WARMUP) continue
                    val w = st.weightKg?.takeIf { it > 0.0 } ?: continue
                    val r = st.reps?.takeIf { it > 0 } ?: continue
                    hadPrior = true
                    if (w > prevBestWeight) prevBestWeight = w
                    val rm = WorkoutCalculators.estimateOneRepMaxEpley(w, r) ?: 0.0
                    if (rm > prevBest1Rm) prevBest1Rm = rm
                }
            }
        }
        if (!hadPrior) return empty

        val cur1Rm = WorkoutCalculators.estimateOneRepMaxEpley(candW, candR) ?: 0.0
        val isWeightPr = candW > prevBestWeight + 0.01
        val is1RmPr = cur1Rm > prevBest1Rm + 0.1
        if (!isWeightPr && !is1RmPr) return empty

        val label = when {
            isWeightPr && is1RmPr -> "Novo PR de carga e 1RM!"
            isWeightPr -> "Novo PR de carga!"
            else -> "Novo PR de 1RM!"
        }
        return LivePrCheckResult(isWeightPr, is1RmPr, label)
    }

    fun rankSwapCandidates(
        exercises: List<Exercise>,
        currentExercise: Exercise,
    ): List<Exercise> = exercises
        .filter { !it.isArchived && it.id != currentExercise.id }
        .sortedWith(
            compareByDescending<Exercise> { it.primaryMuscle == currentExercise.primaryMuscle }
                .thenByDescending { it.isFavorite }
                .thenByDescending { it.equipment != currentExercise.equipment }
                .thenBy { it.name.lowercase() },
        )

    fun computeNextSuggestedTemplate(
        templates: List<WorkoutTemplate>,
        sessions: List<WorkoutSession>,
    ): WorkoutTemplate? {
        val sorted = templates.sortedBy { it.sortOrder }
        if (sorted.isEmpty()) return null
        val lastFromTemplate = sessions
            .filter { it.finishedAtEpochMs != null && it.templateId != null }
            .sortedByDescending { it.finishedAtEpochMs ?: 0L }
            .firstOrNull { s -> sorted.any { it.id == s.templateId } }
            ?: return sorted.first()
        val idx = sorted.indexOfFirst { it.id == lastFromTemplate.templateId }
        return sorted[(idx + 1) % sorted.size]
    }

    fun computeWeeklyMuscleVolume(
        sessions: List<WorkoutSession>,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): List<MuscleWeeklyVolume> {
        val cutoff = nowEpochMs - 7L * 86_400_000L
        val counts = mutableMapOf<MuscleGroup, Int>()
        for (sess in sessions) {
            val finished = sess.finishedAtEpochMs ?: continue
            if (finished < cutoff) continue
            for (ex in sess.exercises) {
                val validSets = ex.sets.count { it.isCompleted && it.setType != SetType.WARMUP }
                if (validSets > 0) {
                    counts[ex.muscleGroupSnapshot] = (counts[ex.muscleGroupSnapshot] ?: 0) + validSets
                }
            }
        }
        return counts.entries
            .map { MuscleWeeklyVolume(it.key, it.value) }
            .sortedByDescending { it.completedWorkingSets }
    }
}
