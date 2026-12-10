package com.abacatudo.fit.domain.calc

import com.abacatudo.fit.domain.model.ExerciseLastReference
import com.abacatudo.fit.domain.model.ExercisePrSummary
import com.abacatudo.fit.domain.model.ExerciseProgressPoint
import com.abacatudo.fit.domain.model.SessionExercise
import com.abacatudo.fit.domain.model.SessionSet
import com.abacatudo.fit.domain.model.SetType
import com.abacatudo.fit.domain.model.SharedWorkoutDetails
import com.abacatudo.fit.domain.model.SharedWorkoutExerciseDetail
import com.abacatudo.fit.domain.model.SharedWorkoutSetDetail
import com.abacatudo.fit.domain.model.TrackingType
import com.abacatudo.fit.domain.model.WorkoutBadge
import com.abacatudo.fit.domain.model.WorkoutPhotoSource
import com.abacatudo.fit.domain.model.WorkoutSession
import java.text.Normalizer
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

object WorkoutCalculators {

    fun computeSetVolumeKg(set: SessionSet): Double {
        if (!set.isCompleted) return 0.0
        val w = set.weightKg ?: return 0.0
        val r = set.reps ?: return 0.0
        if (w <= 0.0 || r <= 0) return 0.0
        return w * r
    }

    fun computeSessionVolumeKg(session: WorkoutSession): Double =
        session.exercises.sumOf { ex ->
            ex.sets.sumOf { computeSetVolumeKg(it) }
        }

    fun computeCompletedSetsCount(session: WorkoutSession): Int =
        session.exercises.sumOf { ex -> ex.sets.count { it.isCompleted } }

    fun estimateOneRepMaxEpley(weightKg: Double?, reps: Int?): Double? {
        val w = weightKg ?: return null
        val r = reps ?: return null
        if (w <= 0.0 || r <= 0) return null
        if (r == 1) return w
        return w * (1.0 + (r.coerceAtMost(30) / 30.0))
    }

    fun computeLastReferenceForExercise(
        sessions: List<WorkoutSession>,
        exerciseId: String,
    ): ExerciseLastReference? {
        val sorted = sessions
            .filter { it.finishedAtEpochMs != null }
            .sortedByDescending { it.finishedAtEpochMs ?: it.startedAtEpochMs }

        for (session in sorted) {
            val matchEx = session.exercises.firstOrNull { it.exerciseId == exerciseId } ?: continue
            val completedSets = matchEx.sets.filter { it.isCompleted }
            if (completedSets.isEmpty()) continue
            val best = completedSets.maxByOrNull { set ->
                (set.weightKg ?: 0.0) * 1000.0 + (set.reps ?: 0) + (set.durationSec ?: 0)
            } ?: completedSets.last()
            val summary = formatSetShortSummary(best, matchEx.trackingTypeSnapshot)
            return ExerciseLastReference(
                setSummary = summary,
                weightKg = best.weightKg,
                reps = best.reps,
                durationSec = best.durationSec,
                distanceKm = best.distanceKm,
            )
        }
        return null
    }

    fun computeExercisePrs(sessions: List<WorkoutSession>): Map<String, ExercisePrSummary> {
        val finished = sessions.filter { it.finishedAtEpochMs != null }
        val grouped = mutableMapOf<String, MutableList<Pair<WorkoutSession, SessionExercise>>>()
        for (session in finished) {
            for (ex in session.exercises) {
                val id = ex.exerciseId ?: continue
                if (ex.sets.any { it.isCompleted }) {
                    grouped.getOrPut(id) { mutableListOf() }.add(session to ex)
                }
            }
        }
        return grouped.mapValues { (exerciseId, occurrences) ->
            var maxWeight: Double? = null
            var best1Rm: Double? = null
            var maxReps: Int? = null
            var maxDur: Int? = null
            var maxDist: Double? = null
            var bestVol: Double? = null
            val latestName = occurrences.maxByOrNull { it.first.startedAtEpochMs }?.second?.exerciseNameSnapshot ?: ""

            for ((_, ex) in occurrences) {
                for (s in ex.sets.filter { it.isCompleted }) {
                    s.weightKg?.takeIf { it > 0.0 }?.let { w ->
                        maxWeight = max(maxWeight ?: 0.0, w)
                    }
                    estimateOneRepMaxEpley(s.weightKg, s.reps)?.let { rm ->
                        best1Rm = max(best1Rm ?: 0.0, rm)
                    }
                    s.reps?.takeIf { it > 0 }?.let { r ->
                        maxReps = max(maxReps ?: 0, r)
                    }
                    s.durationSec?.takeIf { it > 0 }?.let { d ->
                        maxDur = max(maxDur ?: 0, d)
                    }
                    s.distanceKm?.takeIf { it > 0.0 }?.let { km ->
                        maxDist = max(maxDist ?: 0.0, km)
                    }
                    val vol = computeSetVolumeKg(s)
                    if (vol > 0.0) {
                        bestVol = max(bestVol ?: 0.0, vol)
                    }
                }
            }
            ExercisePrSummary(
                exerciseId = exerciseId,
                exerciseName = latestName,
                maxWeightKg = maxWeight,
                bestEstimated1RmKg = best1Rm,
                maxReps = maxReps,
                maxDurationSec = maxDur,
                maxDistanceKm = maxDist,
                bestSetVolumeKg = bestVol,
                totalSessionsCount = occurrences.map { it.first.id }.distinct().size,
            )
        }
    }

    fun computeExerciseProgressSeries(
        sessions: List<WorkoutSession>,
        exerciseId: String,
    ): List<ExerciseProgressPoint> {
        return sessions
            .filter { it.finishedAtEpochMs != null }
            .sortedBy { it.startedAtEpochMs }
            .mapNotNull { session ->
                val sets = session.exercises
                    .filter { it.exerciseId == exerciseId }
                    .flatMap { it.sets }
                    .filter { it.isCompleted }
                if (sets.isEmpty()) return@mapNotNull null
                val maxW = sets.mapNotNull { it.weightKg }.maxOrNull() ?: 0.0
                val best1Rm = sets.mapNotNull { estimateOneRepMaxEpley(it.weightKg, it.reps) }.maxOrNull() ?: 0.0
                val totalVol = sets.sumOf { computeSetVolumeKg(it) }
                ExerciseProgressPoint(
                    dateEpochMs = session.startedAtEpochMs,
                    maxWeightKg = maxW,
                    estimated1RmKg = best1Rm,
                    totalVolumeKg = totalVol,
                )
            }
    }

    fun buildCheckinCaption(session: WorkoutSession): String {
        val completedSets = computeCompletedSetsCount(session)
        val completedExercises = session.exercises.count { ex -> ex.sets.any { it.isCompleted } }
        val durationMin = (session.durationSec / 60).takeIf { it > 0 }
        val base = buildString {
            append(session.title.trim().ifBlank { "Treino" })
            if (completedExercises > 0) {
                append(" • $completedExercises exercício(s), $completedSets série(s)")
            }
            if (durationMin != null) {
                append(" • ${durationMin}min")
            }
            val userNotes = session.notes.trim()
            if (userNotes.isNotBlank()) {
                append(" — $userNotes")
            }
        }
        return base.take(240)
    }

    fun buildWorkoutDetailsSnapshot(
        session: WorkoutSession,
        includeLoads: Boolean,
    ): SharedWorkoutDetails? {
        val cleanExercises = session.exercises
            .mapNotNull { ex ->
                val completed = ex.sets.filter { it.isCompleted }.take(40)
                if (completed.isEmpty()) return@mapNotNull null
                val mappedSets = completed.map { s ->
                    SharedWorkoutSetDetail(
                        setType = s.setType.rawValue,
                        weightKg = if (includeLoads) s.weightKg else null,
                        reps = s.reps,
                        durationSec = s.durationSec,
                        distanceKm = s.distanceKm,
                        effortType = s.effortType?.rawValue,
                        effortValue = s.effortValue,
                    )
                }
                SharedWorkoutExerciseDetail(
                    name = ex.exerciseNameSnapshot.trim().take(100),
                    muscleGroup = ex.muscleGroupSnapshot.labelPtBr.take(40),
                    trackingType = ex.trackingTypeSnapshot.rawValue,
                    supersetGroup = ex.supersetGroupId?.trim()?.take(16),
                    notes = ex.notes.trim().take(160),
                    sets = mappedSets,
                )
            }
            .take(60)

        if (cleanExercises.isEmpty()) return null

        val totalSets = cleanExercises.sumOf { it.sets.size }.coerceIn(0, 500)
        val totalVol = if (includeLoads) {
            val v = computeSessionVolumeKg(session)
            if (v > 0.0) (v * 10.0).roundToInt() / 10.0 else null
        } else {
            null
        }

        return SharedWorkoutDetails(
            schemaVersion = 1,
            sourceApp = "abacatudo_fit",
            title = session.title.trim().ifBlank { "Treino" }.take(80),
            totalSets = totalSets,
            totalVolumeKg = totalVol,
            hideLoads = !includeLoads,
            notes = session.notes.trim().take(240),
            exercises = cleanExercises,
        )
    }

    fun resolveWorkoutBadges(
        photoSource: WorkoutPhotoSource,
        workoutDate: String,
        recordedDate: String,
        exifTakenAtIso: String?,
    ): List<WorkoutBadge> {
        val badges = mutableListOf<WorkoutBadge>()
        if (photoSource == WorkoutPhotoSource.CAMERA && workoutDate == recordedDate) {
            badges += WorkoutBadge.LIVE
        }
        if (photoSource == WorkoutPhotoSource.GALLERY) {
            badges += WorkoutBadge.GALLERY
            val exifDate = exifTakenAtIso?.trim()?.takeIf { it.length >= 10 }?.substring(0, 10)
            if (exifDate != null && exifDate != workoutDate) {
                badges += WorkoutBadge.EXIF_OTHER_DAY
            }
        }
        if (workoutDate < recordedDate) {
            badges += WorkoutBadge.RETROACTIVE
        }
        return badges
    }

    fun computeRemainingTimerSec(endEpochMs: Long, nowEpochMs: Long): Int {
        val diffMs = endEpochMs - nowEpochMs
        if (diffMs <= 0L) return 0
        return ceil(diffMs / 1000.0).toInt().coerceAtLeast(0)
    }

    fun formatDurationMmSs(totalSec: Int): String {
        val safe = totalSec.coerceAtLeast(0)
        val min = safe / 60
        val sec = safe % 60
        return String.format(Locale.US, "%02d:%02d", min, sec)
    }

    fun formatWeightKg(weightKg: Double): String {
        val rounded = weightKg.roundToInt()
        return if (kotlin.math.abs(weightKg - rounded.toDouble()) < 0.05) {
            "$rounded kg"
        } else {
            String.format(Locale.forLanguageTag("pt-BR"), "%.1f kg", weightKg)
        }
    }

    fun formatSetShortSummary(set: SessionSet, trackingType: TrackingType): String {
        val parts = mutableListOf<String>()
        if (trackingType == TrackingType.WEIGHT_REPS && set.weightKg != null) {
            parts += formatWeightKg(set.weightKg)
        }
        if (set.reps != null && set.reps > 0) {
            parts += "${set.reps} reps"
        }
        if (set.durationSec != null && set.durationSec > 0) {
            parts += formatDurationMmSs(set.durationSec)
        }
        if (set.distanceKm != null && set.distanceKm > 0.0) {
            parts += String.format(Locale.forLanguageTag("pt-BR"), "%.2f km", set.distanceKm)
        }
        if (set.setType != SetType.WORKING) {
            parts += "(${set.setType.shortCode})"
        }
        return if (parts.isEmpty()) "—" else parts.joinToString(" × ")
    }

    fun normalizeSearchText(input: String): String {
        val normalized = Normalizer.normalize(input.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
        return Regex("\\p{InCombiningDiacriticalMarks}+").replace(normalized, "")
    }
}
