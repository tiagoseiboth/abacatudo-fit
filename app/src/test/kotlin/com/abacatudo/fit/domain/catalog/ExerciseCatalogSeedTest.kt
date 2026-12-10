package com.abacatudo.fit.domain.catalog

import com.abacatudo.fit.domain.model.MuscleGroup
import com.abacatudo.fit.ui.illustration.ExerciseIllustrationSpecs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseCatalogSeedTest {

    @Test
    fun `seed catalog has at least 115 unique exercises covering all 12 muscle groups including forearms and mobility`() {
        val all = ExerciseCatalogSeed.all
        assertTrue("Expected at least 115 exercises, got ${all.size}", all.size >= 115)
        assertEquals("Duplicate IDs found", all.size, all.map { it.id }.distinct().size)
        assertEquals("Duplicate slugs found", all.size, all.map { it.slug }.distinct().size)

        val byGroup = all.groupBy { it.primaryMuscle }
        MuscleGroup.entries.forEach { mg ->
            assertTrue("Missing exercises for ${mg.name}", (byGroup[mg]?.size ?: 0) > 0)
        }
        assertTrue("Expected >= 4 forearm exercises", (byGroup[MuscleGroup.FOREARMS]?.size ?: 0) >= 4)
        assertTrue("Expected >= 15 mobility/stretching exercises", (byGroup[MuscleGroup.MOBILITY]?.size ?: 0) >= 15)
    }

    @Test
    fun `every exercise has a valid 2-view vector illustration spec`() {
        ExerciseCatalogSeed.all.forEach { ex ->
            assertTrue(
                "Missing dual-view illustration spec for ${ex.slug} (key=${ex.illustrationKey})",
                ExerciseIllustrationSpecs.hasSpecFor(ex.illustrationKey),
            )
            val spec = ExerciseIllustrationSpecs.resolve(ex.illustrationKey)
            assertEquals("Lateral", spec.viewA.viewLabel)
            assertTrue(spec.viewB.viewLabel == "Superior" || spec.viewB.viewLabel == "Frontal")
        }
    }
}
