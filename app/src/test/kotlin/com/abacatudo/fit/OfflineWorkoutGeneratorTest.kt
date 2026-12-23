package com.abacatudo.fit

import com.abacatudo.fit.domain.calc.OfflineWorkoutGenerator
import com.abacatudo.fit.domain.calc.WorkoutGeneratorRequest
import com.abacatudo.fit.domain.catalog.ExerciseCatalogSeed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineWorkoutGeneratorTest {
    @Test
    fun generatesValidCatalogSlugsForAllDays() {
        val validSlugs = ExerciseCatalogSeed.all.map { it.slug }.toSet()
        val plan = OfflineWorkoutGenerator.generate(
            WorkoutGeneratorRequest(
                goal = "hypertrophy",
                level = "intermediate",
                daysPerWeek = 3,
                durationMin = 60,
                equipment = "full_gym",
            ),
            ExerciseCatalogSeed.all,
        )
        assertEquals("offline", plan.source)
        assertEquals(3, plan.days.size)
        for (day in plan.days) {
            assertTrue(day.exercises.isNotEmpty())
            for (ex in day.exercises) {
                assertTrue("Slug inválido: ${ex.slug}", ex.slug in validSlugs)
            }
        }
    }
}
