package com.abacatudo.fit.domain.calc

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
}
