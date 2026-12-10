package com.abacatudo.fit.domain.calc

import com.abacatudo.fit.domain.model.EffortType
import com.abacatudo.fit.domain.model.MuscleGroup
import com.abacatudo.fit.domain.model.SessionExercise
import com.abacatudo.fit.domain.model.SessionSet
import com.abacatudo.fit.domain.model.SetType
import com.abacatudo.fit.domain.model.TrackingType
import com.abacatudo.fit.domain.model.WorkoutBadge
import com.abacatudo.fit.domain.model.WorkoutCategory
import com.abacatudo.fit.domain.model.WorkoutPhotoSource
import com.abacatudo.fit.domain.model.WorkoutSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset

class WorkoutCalculatorsTest {

    @Test
    fun `computes set volume, session volume, 1RM Epley and last reference correctly`() {
        val completed = SessionSet("s1", "se1", 0, SetType.WORKING, weightKg = 80.0, reps = 10, isCompleted = true)
        val incomplete = SessionSet("s2", "se1", 1, SetType.WORKING, weightKg = 100.0, reps = 10, isCompleted = false)
        val session = WorkoutSession(
            id = "ses1",
            title = "Treino A",
            category = WorkoutCategory.STRENGTH,
            startedAtEpochMs = 1_000L,
            finishedAtEpochMs = 2_000L,
            durationSec = 2400,
            exercises = listOf(
                SessionExercise("se1", "ses1", "seed_supino_reto_barra", "Supino reto", TrackingType.WEIGHT_REPS, MuscleGroup.CHEST, 0, sets = listOf(completed, incomplete)),
            ),
        )

        assertEquals(800.0, WorkoutCalculators.computeSetVolumeKg(completed), 0.01)
        assertEquals(0.0, WorkoutCalculators.computeSetVolumeKg(incomplete), 0.01)
        assertEquals(800.0, WorkoutCalculators.computeSessionVolumeKg(session), 0.01)
        assertEquals(106.66, WorkoutCalculators.estimateOneRepMaxEpley(80.0, 10) ?: 0.0, 0.1)

        val ref = WorkoutCalculators.computeLastReferenceForExercise(listOf(session), "seed_supino_reto_barra")
        assertNotNull(ref)
        assertEquals(80.0, ref?.weightKg ?: 0.0, 0.01)
        assertEquals(10, ref?.reps)
    }

    @Test
    fun `buildWorkoutDetailsSnapshot respects includeLoads false and caption max 240 chars`() {
        val s1 = SessionSet("s1", "se1", 0, SetType.WARMUP, weightKg = 40.0, reps = 12, isCompleted = true)
        val s2 = SessionSet("s2", "se1", 1, SetType.WORKING, weightKg = 70.0, reps = 8, isCompleted = true)
        val s3 = SessionSet("s3", "se1", 2, SetType.WORKING, weightKg = 70.0, reps = 8, isCompleted = false)
        val session = WorkoutSession(
            id = "ses2",
            title = "A".repeat(120),
            category = WorkoutCategory.STRENGTH,
            startedAtEpochMs = 1_000L,
            finishedAtEpochMs = 2_000L,
            durationSec = 3000,
            notes = "N".repeat(250),
            exercises = listOf(
                SessionExercise("se1", "ses2", "ex1", "Supino", TrackingType.WEIGHT_REPS, MuscleGroup.CHEST, 0, sets = listOf(s1, s2, s3)),
            ),
        )

        assertTrue(WorkoutCalculators.buildCheckinCaption(session).length <= 240)

        val hidden = WorkoutCalculators.buildWorkoutDetailsSnapshot(session, includeLoads = false)
        assertNotNull(hidden)
        assertEquals(true, hidden?.hideLoads)
        assertNull(hidden?.totalVolumeKg)
        assertEquals(2, hidden?.totalSets)
        assertNull(hidden?.exercises?.first()?.sets?.first()?.weightKg)

        val visible = WorkoutCalculators.buildWorkoutDetailsSnapshot(session, includeLoads = true)
        assertEquals(false, visible?.hideLoads)
        assertEquals(1040.0, visible?.totalVolumeKg ?: 0.0, 0.1)
    }

    @Test
    fun `resolveWorkoutBadges differentiates live, gallery, retroactive and exif mismatch`() {
        assertEquals(
            listOf(WorkoutBadge.LIVE),
            WorkoutCalculators.resolveWorkoutBadges(WorkoutPhotoSource.CAMERA, "2026-12-10", "2026-12-10", null),
        )
        assertEquals(
            listOf(WorkoutBadge.GALLERY, WorkoutBadge.EXIF_OTHER_DAY, WorkoutBadge.RETROACTIVE),
            WorkoutCalculators.resolveWorkoutBadges(WorkoutPhotoSource.GALLERY, "2026-12-08", "2026-12-10", "2026-12-05T10:00:00"),
        )
    }

    @Test
    fun `computeProgressionSuggestion handles weight increase, rep progression, and max effort`() {
        val hitTop = WorkoutSession(
            id = "s-top",
            title = "Peito",
            category = WorkoutCategory.STRENGTH,
            startedAtEpochMs = 1_000L,
            finishedAtEpochMs = 2_000L,
            exercises = listOf(
                SessionExercise(
                    id = "se-1",
                    sessionId = "s-top",
                    exerciseId = "bench",
                    exerciseNameSnapshot = "Supino",
                    trackingTypeSnapshot = TrackingType.WEIGHT_REPS,
                    muscleGroupSnapshot = MuscleGroup.CHEST,
                    orderIndex = 0,
                    sets = listOf(
                        SessionSet("1", "se-1", 0, SetType.WORKING, weightKg = 80.0, reps = 10, effortType = EffortType.RPE, effortValue = 8.0, isCompleted = true),
                    ),
                ),
            ),
        )
        val upWeight = WorkoutCalculators.computeProgressionSuggestion(listOf(hitTop), "bench", TrackingType.WEIGHT_REPS, "8-10")
        assertEquals(82.5, upWeight?.suggestedWeightKg ?: 0.0, 0.01)
        assertEquals(8, upWeight?.suggestedReps)

        val maxed = WorkoutSession(
            id = "s-max",
            title = "Peito",
            category = WorkoutCategory.STRENGTH,
            startedAtEpochMs = 3_000L,
            finishedAtEpochMs = 4_000L,
            exercises = listOf(
                SessionExercise(
                    id = "se-2",
                    sessionId = "s-max",
                    exerciseId = "bench",
                    exerciseNameSnapshot = "Supino",
                    trackingTypeSnapshot = TrackingType.WEIGHT_REPS,
                    muscleGroupSnapshot = MuscleGroup.CHEST,
                    orderIndex = 0,
                    sets = listOf(
                        SessionSet("2", "se-2", 0, SetType.WORKING, weightKg = 82.5, reps = 8, effortType = EffortType.RPE, effortValue = 9.5, isCompleted = true),
                    ),
                ),
            ),
        )
        val consolidate = WorkoutCalculators.computeProgressionSuggestion(listOf(hitTop, maxed), "bench", TrackingType.WEIGHT_REPS, "8-10")
        assertEquals(82.5, consolidate?.suggestedWeightKg ?: 0.0, 0.01)
        assertEquals(8, consolidate?.suggestedReps)

        val bw = WorkoutSession(
            id = "s-bw",
            title = "Calistenia",
            category = WorkoutCategory.STRENGTH,
            startedAtEpochMs = 5_000L,
            finishedAtEpochMs = 6_000L,
            exercises = listOf(
                SessionExercise(
                    id = "se-3",
                    sessionId = "s-bw",
                    exerciseId = "pullup",
                    exerciseNameSnapshot = "Barra fixa",
                    trackingTypeSnapshot = TrackingType.BODYWEIGHT_REPS,
                    muscleGroupSnapshot = MuscleGroup.BACK,
                    orderIndex = 0,
                    sets = listOf(
                        SessionSet("3", "se-3", 0, SetType.WORKING, reps = 9, isCompleted = true),
                    ),
                ),
            ),
        )
        val bwSug = WorkoutCalculators.computeProgressionSuggestion(listOf(bw), "pullup", TrackingType.BODYWEIGHT_REPS)
        assertNull(bwSug?.suggestedWeightKg)
        assertEquals(10, bwSug?.suggestedReps)
    }

    @Test
    fun `computeBarbellPlates calculates symmetric plates and remainders cleanly`() {
        val exact = WorkoutCalculators.computeBarbellPlates(targetWeightKg = 100.0, barWeightKg = 20.0)
        assertEquals(100.0, exact.achievedWeightKg, 0.01)
        assertEquals(listOf(25.0, 15.0), exact.perSidePlatesKg)
        assertEquals(0.0, exact.remainderKg, 0.01)

        val odd = WorkoutCalculators.computeBarbellPlates(targetWeightKg = 66.0, barWeightKg = 20.0)
        assertEquals(65.0, odd.achievedWeightKg, 0.01)
        assertEquals(listOf(20.0, 2.5), odd.perSidePlatesKg)
        assertEquals(1.0, odd.remainderKg, 0.01)
    }

    @Test
    fun `computeConsistencySummary tracks trained days, checkin dots, and weekly goal streaks`() {
        fun sessionOn(day: LocalDate, linkedCheckin: String? = null): WorkoutSession {
            val epochMs = day.atTime(10, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
            return WorkoutSession(
                id = "ses_${day}",
                title = "Treino",
                category = WorkoutCategory.STRENGTH,
                startedAtEpochMs = epochMs - 3_600_000L,
                finishedAtEpochMs = epochMs,
                linkedCheckinId = linkedCheckin,
            )
        }
        val sessions = listOf(
            // Semana 1 (2026-11-30..2026-12-06): 2 dias -> meta 2 batida
            sessionOn(LocalDate.of(2026, 12, 1), linkedCheckin = "chk-1"),
            sessionOn(LocalDate.of(2026, 12, 3)),
            // Semana 2 (2026-12-07..2026-12-13): 2 dias -> meta 2 batida (ofensiva = 2)
            sessionOn(LocalDate.of(2026, 12, 8), linkedCheckin = "chk-2"),
            sessionOn(LocalDate.of(2026, 12, 10)),
        )
        val summary = WorkoutCalculators.computeConsistencySummary(
            sessions = sessions,
            month = YearMonth.of(2026, 12),
            weeklyGoal = 2,
            today = LocalDate.of(2026, 12, 10),
            zoneId = ZoneOffset.UTC,
        )
        assertEquals(4, summary.trainedDaysInMonth.size)
        assertEquals(setOf(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 8)), summary.syncedCheckinDaysInMonth)
        assertEquals(2, summary.workoutsThisWeek)
        assertEquals(2, summary.currentWeekStreak)
        assertEquals(2, summary.bestWeekStreak)
    }
}
