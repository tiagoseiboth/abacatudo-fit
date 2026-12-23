package com.abacatudo.fit

import com.abacatudo.fit.domain.calc.QolCalculators
import com.abacatudo.fit.domain.model.Exercise
import com.abacatudo.fit.domain.model.MuscleGroup
import com.abacatudo.fit.domain.model.SessionExercise
import com.abacatudo.fit.domain.model.SessionSet
import com.abacatudo.fit.domain.model.SetType
import com.abacatudo.fit.domain.model.TrackingType
import com.abacatudo.fit.domain.model.ViewPairType
import com.abacatudo.fit.domain.model.WorkoutSession
import com.abacatudo.fit.domain.model.WorkoutTemplate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QolCalculatorsTest {
    @Test
    fun generatesRoundedWarmupSets() {
        val warmups = QolCalculators.generateWarmupSets(100.0, 2.5)
        assertEquals(3, warmups.size)
        assertEquals(40.0, warmups[0].weightKg, 0.01)
        assertEquals(60.0, warmups[1].weightKg, 0.01)
        assertEquals(80.0, warmups[2].weightKg, 0.01)
    }

    @Test
    fun detectsLivePrAndWeeklyVolume() {
        val now = System.currentTimeMillis()
        val prev = WorkoutSession(
            id = "s1",
            templateId = "t1",
            title = "A",
            startedAtEpochMs = now - 86_400_000L,
            finishedAtEpochMs = now - 80_000_000L,
            exercises = listOf(
                SessionExercise(
                    id = "se1",
                    sessionId = "s1",
                    exerciseId = "seed_supino",
                    exerciseNameSnapshot = "Supino",
                    muscleGroupSnapshot = MuscleGroup.CHEST,
                    orderIndex = 0,
                    sets = listOf(
                        SessionSet(id = "st1", sessionExerciseId = "se1", orderIndex = 0, weightKg = 80.0, reps = 10, isCompleted = true),
                    ),
                ),
            ),
        )
        val pr = QolCalculators.detectLivePr(
            finishedSessions = listOf(prev),
            exerciseId = "seed_supino",
            candidate = SessionSet(id = "new_st", sessionExerciseId = "cur", orderIndex = 0, weightKg = 85.0, reps = 10, setType = SetType.WORKING),
        )
        assertTrue(pr.isAnyPr)
        assertTrue(pr.isWeightPr)

        val vol = QolCalculators.computeWeeklyMuscleVolume(listOf(prev), now)
        assertEquals(MuscleGroup.CHEST, vol.first().muscle)
        assertEquals(1, vol.first().completedWorkingSets)
    }

    @Test
    fun ranksSwapCandidatesAndRotatesTemplates() {
        fun ex(id: String, name: String, muscle: MuscleGroup, eq: String, fav: Boolean = false) =
            Exercise(id, id, name, muscle, emptyList(), eq, TrackingType.WEIGHT_REPS, "squat", ViewPairType.LATERAL_FRONT, "ok", isFavorite = fav)

        val cur = ex("cur", "Supino Barra", MuscleGroup.CHEST, "Barra")
        val ranked = QolCalculators.rankSwapCandidates(
            listOf(
                cur,
                ex("legs", "Agacho", MuscleGroup.QUADS, "Barra", fav = true),
                ex("altFav", "Supino Halter", MuscleGroup.CHEST, "Halteres", fav = true),
                ex("sameEq", "Supino Fechado", MuscleGroup.CHEST, "Barra"),
            ),
            cur,
        )
        assertEquals(listOf("altFav", "sameEq", "legs"), ranked.map { it.id })

        val tA = WorkoutTemplate(id = "t1", name = "A", sortOrder = 0)
        val tB = WorkoutTemplate(id = "t2", name = "B", sortOrder = 1)
        val next = QolCalculators.computeNextSuggestedTemplate(
            listOf(tA, tB),
            listOf(WorkoutSession(id = "s1", templateId = "t1", title = "A", startedAtEpochMs = 1, finishedAtEpochMs = 2)),
        )
        assertEquals("t2", next?.id)
    }
}
