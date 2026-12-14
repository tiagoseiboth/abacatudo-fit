package com.abacatudo.fit.ui.illustration

import com.abacatudo.fit.domain.catalog.ExerciseCatalogSeed
import com.abacatudo.fit.domain.model.Exercise
import com.abacatudo.fit.domain.model.MuscleGroup
import com.abacatudo.fit.domain.model.TrackingType
import com.abacatudo.fit.domain.model.ViewPairType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Exercise3DRegistryTest {

    @Test
    fun allSeedExercisesHaveSupported3DKey() {
        val exercises = ExerciseCatalogSeed.all
        assertTrue("Catalog must have 121 exercises", exercises.size >= 121)

        val missing = exercises
            .map { it.illustrationKey }
            .distinct()
            .filter { it !in Exercise3DRegistry.SUPPORTED_3D_KEYS }

        assertEquals("Every catalog illustrationKey must be mapped in 3D registry", emptyList<String>(), missing)
    }

    @Test
    fun jsAnimationsFileDefinesAllSupported3DKeys() {
        val candidates = listOf(
            File("src/main/assets/viewer3d/animations.js"),
            File("app/src/main/assets/viewer3d/animations.js"),
        )
        val jsFile = candidates.firstOrNull { it.exists() }
            ?: error("Could not locate animations.js from ${File(".").absolutePath}")

        val text = jsFile.readText(Charsets.UTF_8)
        val missingInJs = Exercise3DRegistry.SUPPORTED_3D_KEYS.filter { key ->
            !Regex("""\b${Regex.escape(key)}\s*:""").containsMatchIn(text)
        }
        assertEquals("All 77 keys must be defined in animations.js", emptyList<String>(), missingInJs)
    }

    @Test
    fun customExerciseFallsBackByPrimaryMuscleAndBuildsValidJson() {
        val custom = Exercise(
            id = "custom_01",
            slug = "custom_01",
            name = "Meu supino especial",
            primaryMuscle = MuscleGroup.CHEST,
            secondaryMuscles = listOf(MuscleGroup.TRICEPS, MuscleGroup.SHOULDERS),
            equipment = "Halteres",
            trackingType = TrackingType.WEIGHT_REPS,
            illustrationKey = "unknown_custom_key_xyz",
            viewPairType = ViewPairType.LATERAL_TOP,
            instructionsText = "Execução personalizada",
            isCustom = true,
        )

        val resolved = Exercise3DRegistry.resolveKeyOrFallback(custom.illustrationKey, custom.primaryMuscle)
        assertEquals("bench_press_flat", resolved)

        val json = Exercise3DRegistry.buildPayloadJson(custom)
        assertTrue(json.contains("\"illustrationKey\":\"bench_press_flat\""))
        assertTrue(json.contains("\"primaryMuscle\":\"chest\""))
        assertTrue(json.contains("\"triceps\""))
        assertTrue(json.contains("\"shoulders\""))
    }

    @Test
    fun clampPhaseHandlesBoundsAndNonFinite() {
        assertEquals(0f, Exercise3DRegistry.clampPhase(-0.3f), 0.0001f)
        assertEquals(0.45f, Exercise3DRegistry.clampPhase(0.45f), 0.0001f)
        assertEquals(1f, Exercise3DRegistry.clampPhase(1.8f), 0.0001f)
        assertEquals(0f, Exercise3DRegistry.clampPhase(Float.NaN), 0.0001f)
        assertEquals(0f, Exercise3DRegistry.clampPhase(Float.POSITIVE_INFINITY), 0.0001f)
    }
}
