package com.abacatudo.fit.domain.calc

import com.abacatudo.fit.domain.model.EffortType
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
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

data class ProgressionSuggestion(
    val suggestedWeightKg: Double?,
    val suggestedReps: Int?,
    val labelPtBr: String,
    val reasonPtBr: String,
)

data class BarbellPlateBreakdown(
    val targetWeightKg: Double,
    val barWeightKg: Double,
    val achievedWeightKg: Double,
    val perSidePlatesKg: List<Double>,
    val remainderKg: Double,
)

data class ConsistencySummary(
    val trainedDaysInMonth: Map<LocalDate, Int>,
    val syncedCheckinDaysInMonth: Set<LocalDate>,
    val workoutsThisWeek: Int,
    val weeklyGoal: Int,
    val currentWeekStreak: Int,
    val bestWeekStreak: Int,
)

object WorkoutCalculators {

    val STANDARD_PLATES_KG: List<Double> = listOf(25.0, 20.0, 15.0, 10.0, 5.0, 2.5, 2.0, 1.25, 1.0)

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

    fun computeProgressionSuggestion(
        sessions: List<WorkoutSession>,
        exerciseId: String,
        trackingType: TrackingType,
        targetRepsLabel: String? = null,
    ): ProgressionSuggestion? {
        if (trackingType != TrackingType.WEIGHT_REPS && trackingType != TrackingType.BODYWEIGHT_REPS) {
            return null
        }

        val sortedFinished = sessions
            .filter { it.finishedAtEpochMs != null }
            .sortedByDescending { it.finishedAtEpochMs ?: it.startedAtEpochMs }

        var lastCompletedSets: List<SessionSet>? = null
        for (sess in sortedFinished) {
            val matchEx = sess.exercises.firstOrNull { it.exerciseId == exerciseId } ?: continue
            val allCompleted = matchEx.sets.filter { it.isCompleted }
            if (allCompleted.isEmpty()) continue
            val working = allCompleted.filter { it.setType == SetType.WORKING }
            lastCompletedSets = if (working.isNotEmpty()) working else allCompleted
            break
        }
        val completed = lastCompletedSets ?: return null

        val (lower, upper) = parseRepRange(targetRepsLabel)

        if (trackingType == TrackingType.BODYWEIGHT_REPS) {
            val maxReps = completed.mapNotNull { it.reps?.takeIf { r -> r > 0 } }.maxOrNull() ?: return null
            val nextReps = maxReps + 1
            return ProgressionSuggestion(
                suggestedWeightKg = null,
                suggestedReps = nextReps,
                labelPtBr = "Meta: $nextReps reps",
                reasonPtBr = "Tente +1 repetição em relação à última sessão.",
            )
        }

        val validSets = completed.filter { (it.weightKg ?: 0.0) > 0.0 && (it.reps ?: 0) > 0 }
        if (validSets.isEmpty()) return null

        val topWeight = validSets.maxOf { it.weightKg!! }
        val setsAtTop = validSets.filter { abs(it.weightKg!! - topWeight) < 0.05 }
        val minReps = setsAtTop.minOf { it.reps!! }
        val maxReps = setsAtTop.maxOf { it.reps!! }

        val maxedOutEffort = setsAtTop.any { s ->
            val v = s.effortValue ?: return@any false
            (s.effortType == EffortType.RPE && v >= 9.5) || (s.effortType == EffortType.RIR && v <= 0.5)
        }

        if (maxedOutEffort) {
            return ProgressionSuggestion(
                suggestedWeightKg = topWeight,
                suggestedReps = maxReps,
                labelPtBr = "Meta: ${formatWeightKg(topWeight)} × $maxReps",
                reasonPtBr = "Esforço máximo na última sessão — consolide a carga.",
            )
        }

        if (minReps >= upper) {
            val inc = if (topWeight >= 20.0) 2.5 else 1.0
            val nextW = ((topWeight + inc) * 2.0).roundToInt() / 2.0
            return ProgressionSuggestion(
                suggestedWeightKg = nextW,
                suggestedReps = lower,
                labelPtBr = "Meta: ${formatWeightKg(nextW)} × $lower",
                reasonPtBr = "Você bateu $minReps+ reps na última — suba +${formatWeightKg(inc)}.",
            )
        }

        val nextReps = maxReps + 1
        return ProgressionSuggestion(
            suggestedWeightKg = topWeight,
            suggestedReps = nextReps,
            labelPtBr = "Meta: ${formatWeightKg(topWeight)} × $nextReps",
            reasonPtBr = "Tente +1 rep mantendo ${formatWeightKg(topWeight)}.",
        )
    }

    private fun parseRepRange(targetRepsLabel: String?): Pair<Int, Int> {
        val raw = targetRepsLabel?.trim().orEmpty()
        if (raw.isNotEmpty()) {
            val rangeMatch = Regex("(\\d+)\\s*[-–a]\\s*(\\d+)").find(raw)
            if (rangeMatch != null) {
                val a = rangeMatch.groupValues[1].toIntOrNull()
                val b = rangeMatch.groupValues[2].toIntOrNull()
                if (a != null && b != null && a > 0 && b >= a) {
                    return a to b
                }
            }
            val singleMatch = Regex("(\\d+)").find(raw)
            if (singleMatch != null) {
                val n = singleMatch.groupValues[1].toIntOrNull()
                if (n != null && n > 0) {
                    return (n - 2).coerceAtLeast(1) to n
                }
            }
        }
        return 8 to 10
    }

    fun computeBarbellPlates(
        targetWeightKg: Double,
        barWeightKg: Double = 20.0,
        availablePlatesKg: List<Double> = STANDARD_PLATES_KG,
    ): BarbellPlateBreakdown {
        val safeBar = barWeightKg.coerceAtLeast(0.0)
        val safeTarget = targetWeightKg.coerceAtLeast(0.0)
        if (safeTarget <= safeBar + 1e-4) {
            return BarbellPlateBreakdown(
                targetWeightKg = safeTarget,
                barWeightKg = safeBar,
                achievedWeightKg = (safeBar * 100.0).roundToInt() / 100.0,
                perSidePlatesKg = emptyList(),
                remainderKg = 0.0,
            )
        }
        val sortedPlates = availablePlatesKg.filter { it > 0.0 }.distinct().sortedDescending()
        var remainingPerSide = (safeTarget - safeBar) / 2.0
        val chosen = mutableListOf<Double>()
        for (plate in sortedPlates) {
            while (remainingPerSide + 1e-4 >= plate && chosen.size < 24) {
                chosen += plate
                remainingPerSide -= plate
            }
        }
        val achieved = ((safeBar + chosen.sum() * 2.0) * 100.0).roundToInt() / 100.0
        val rem = ((safeTarget - achieved).coerceAtLeast(0.0) * 100.0).roundToInt() / 100.0
        return BarbellPlateBreakdown(
            targetWeightKg = safeTarget,
            barWeightKg = safeBar,
            achievedWeightKg = achieved,
            perSidePlatesKg = chosen,
            remainderKg = rem,
        )
    }

    fun computeConsistencySummary(
        sessions: List<WorkoutSession>,
        month: YearMonth,
        weeklyGoal: Int,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): ConsistencySummary {
        val safeGoal = weeklyGoal.coerceIn(1, 7)
        val finished = sessions.filter { it.finishedAtEpochMs != null }

        val trainedInMonth = mutableMapOf<LocalDate, Int>()
        val syncedCheckinsInMonth = mutableSetOf<LocalDate>()
        val distinctDaysAllTime = mutableSetOf<LocalDate>()

        for (sess in finished) {
            val ms = sess.finishedAtEpochMs ?: continue
            val date = Instant.ofEpochMilli(ms).atZone(zoneId).toLocalDate()
            distinctDaysAllTime += date
            if (YearMonth.from(date) == month) {
                trainedInMonth[date] = (trainedInMonth[date] ?: 0) + 1
                if (!sess.linkedCheckinId.isNullOrBlank()) {
                    syncedCheckinsInMonth += date
                }
            }
        }

        val byWeek = distinctDaysAllTime.groupBy { d ->
            d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        }
        val thisMonday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val workoutsThisWeek = byWeek[thisMonday]?.size ?: 0

        var cursor = if (workoutsThisWeek >= safeGoal) thisMonday else thisMonday.minusWeeks(1)
        var currentStreak = 0
        while ((byWeek[cursor]?.size ?: 0) >= safeGoal) {
            currentStreak += 1
            cursor = cursor.minusWeeks(1)
        }

        val goalMetWeeks = byWeek.filterValues { it.size >= safeGoal }.keys.sorted()
        var bestStreak = 0
        var run = 0
        var prevWeek: LocalDate? = null
        for (week in goalMetWeeks) {
            run = if (prevWeek != null && ChronoUnit.WEEKS.between(prevWeek, week) == 1L) {
                run + 1
            } else {
                1
            }
            if (run > bestStreak) bestStreak = run
            prevWeek = week
        }

        return ConsistencySummary(
            trainedDaysInMonth = trainedInMonth,
            syncedCheckinDaysInMonth = syncedCheckinsInMonth,
            workoutsThisWeek = workoutsThisWeek,
            weeklyGoal = safeGoal,
            currentWeekStreak = currentStreak,
            bestWeekStreak = bestStreak,
        )
    }
}
