package com.abacatudo.fit.data.transfer

import com.abacatudo.fit.domain.catalog.ExerciseCatalogSeed
import com.abacatudo.fit.domain.model.MuscleGroup
import com.abacatudo.fit.domain.model.TemplateExerciseItem
import com.abacatudo.fit.domain.model.TrackingType
import com.abacatudo.fit.domain.model.WorkoutCategory
import com.abacatudo.fit.domain.model.WorkoutTemplate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TemplateTransferSerializerTest {

    @Test
    fun `exports and re-imports template creating missing custom exercises automatically`() {
        val catalog = ExerciseCatalogSeed.all
        val bench = catalog.first { it.slug == "supino_reto_barra" }
        val customTemp = bench.copy(
            id = "custom_friend_ex",
            slug = "supino_guilhotina_amigo",
            name = "Supino Guilhotina Especial",
            primaryMuscle = MuscleGroup.CHEST,
            trackingType = TrackingType.WEIGHT_REPS,
        )
        val tpl = WorkoutTemplate(
            id = "tpl-1",
            name = "Treino Peito",
            description = "Foco superior",
            defaultCategory = WorkoutCategory.STRENGTH,
            exercises = listOf(
                TemplateExerciseItem("i1", "tpl-1", bench.id, 0, "ss-1", 4, "8-10", null, 120, "Pausa embaixo"),
                TemplateExerciseItem("i2", "tpl-1", customTemp.id, 1, "ss-1", 3, "12", null, 90, ""),
            ),
        )
        val map = (catalog + customTemp).associateBy { it.id }

        val jsonStr = TemplateTransferSerializer.exportToJson(tpl, map)
        val whatsapp = TemplateTransferSerializer.exportToWhatsappText(tpl, map)
        assertTrue(whatsapp.contains("Treino Peito"))
        assertTrue(whatsapp.contains("[Bi-set]"))

        val imported = TemplateTransferSerializer.importFromJson(jsonStr, catalog, nowEpochMs = 5_000L)
        assertTrue(imported.isSuccess)
        val plan = imported.getOrThrow()
        assertEquals("Treino Peito", plan.template.name)
        assertEquals(2, plan.template.exercises.size)
        assertEquals(1, plan.missingExercisesToCreate.size)
        assertEquals("Supino Guilhotina Especial", plan.missingExercisesToCreate.first().name)
        assertEquals(bench.id, plan.template.exercises[0].exerciseId)
    }
}
