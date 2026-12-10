package com.abacatudo.fit.domain.catalog

import com.abacatudo.fit.domain.model.TemplateExerciseItem
import com.abacatudo.fit.domain.model.WorkoutCategory
import com.abacatudo.fit.domain.model.WorkoutTemplate

/** Fichas sugeridas opcionais (aplicadas somente quando o usuário toca para importar/criar). */
object StarterWorkoutTemplates {

    data class StarterPreset(
        val key: String,
        val name: String,
        val description: String,
        val category: WorkoutCategory,
        val items: List<StarterPresetExercise>,
    )

    data class StarterPresetExercise(
        val slug: String,
        val sets: Int,
        val reps: String,
        val durationSec: Int? = null,
        val restSec: Int = 90,
        val supersetGroup: String? = null,
    )

    val presets: List<StarterPreset> = listOf(
        StarterPreset(
            key = "push_a",
            name = "Treino A — Peito, Ombros e Tríceps",
            description = "Base clássica de empurrar (Push) equilibrada.",
            category = WorkoutCategory.STRENGTH,
            items = listOf(
                StarterPresetExercise("supino_reto_barra", 4, "6-10", restSec = 120),
                StarterPresetExercise("supino_inclinado_halteres", 3, "8-12", restSec = 90),
                StarterPresetExercise("crucifixo_inclinado_halteres", 3, "10-12", restSec = 75),
                StarterPresetExercise("desenvolvimento_halteres", 3, "8-12", restSec = 90),
                StarterPresetExercise("elevacao_lateral_halteres", 3, "12-15", restSec = 60),
                StarterPresetExercise("triceps_pulley_corda", 3, "10-12", restSec = 75),
                StarterPresetExercise("triceps_frances_halter", 3, "10-12", restSec = 75),
            ),
        ),
        StarterPreset(
            key = "pull_b",
            name = "Treino B — Costas, Posteriores de Ombro e Bíceps",
            description = "Puxadas, remadas e flexores de cotovelo.",
            category = WorkoutCategory.STRENGTH,
            items = listOf(
                StarterPresetExercise("puxada_frontal_aberta", 4, "8-12", restSec = 90),
                StarterPresetExercise("remada_curvada_barra", 4, "6-10", restSec = 120),
                StarterPresetExercise("remada_baixa_triangulo", 3, "10-12", restSec = 90),
                StarterPresetExercise("face_pull", 3, "12-15", restSec = 60),
                StarterPresetExercise("rosca_direta_barra", 3, "8-12", restSec = 75),
                StarterPresetExercise("rosca_martelo", 3, "10-12", restSec = 75),
            ),
        ),
        StarterPreset(
            key = "legs_c",
            name = "Treino C — Pernas e Core",
            description = "Quadríceps, posterior, panturrilha e abdômen.",
            category = WorkoutCategory.STRENGTH,
            items = listOf(
                StarterPresetExercise("agachamento_livre", 4, "6-10", restSec = 150),
                StarterPresetExercise("leg_press_45", 3, "10-12", restSec = 120),
                StarterPresetExercise("cadeira_extensora", 3, "12-15", restSec = 75),
                StarterPresetExercise("terra_romeno", 3, "8-10", restSec = 120),
                StarterPresetExercise("mesa_flexora", 3, "10-12", restSec = 75),
                StarterPresetExercise("panturrilha_em_pe", 4, "12-15", restSec = 60),
                StarterPresetExercise("prancha_isometrica", 3, "45s", durationSec = 45, restSec = 60),
            ),
        ),
        StarterPreset(
            key = "mobility_flow",
            name = "Rotina de Alongamento & Mobilidade",
            description = "Fluxo rápido de 15 min para coluna, ombros, quadril e tornozelo.",
            category = WorkoutCategory.MOBILITY,
            items = listOf(
                StarterPresetExercise("mob_gato_vaca", 2, "10 reps", restSec = 30),
                StarterPresetExercise("mob_rotacao_toracica", 2, "8/lado", restSec = 30),
                StarterPresetExercise("mob_ombro_bastao", 2, "10 reps", restSec = 30),
                StarterPresetExercise("mob_quadril_90_90", 2, "10 reps", restSec = 30),
                StarterPresetExercise("along_flexores_quadril", 2, "30s/lado", durationSec = 30, restSec = 30),
                StarterPresetExercise("mob_tornozelo_parede", 2, "10/lado", restSec = 30),
                StarterPresetExercise("along_postura_crianca", 2, "40s", durationSec = 40, restSec = 30),
            ),
        ),
    )

    fun instantiate(preset: StarterPreset, nowEpochMs: Long): WorkoutTemplate {
        val templateId = "tpl_starter_${preset.key}_$nowEpochMs"
        val items = preset.items.mapIndexed { idx, ex ->
            TemplateExerciseItem(
                id = "${templateId}_item_$idx",
                templateId = templateId,
                exerciseId = "seed_${ex.slug}",
                orderIndex = idx,
                supersetGroupId = ex.supersetGroup,
                targetSetsCount = ex.sets,
                targetRepsLabel = ex.reps,
                targetDurationSec = ex.durationSec,
                restSec = ex.restSec,
            )
        }
        return WorkoutTemplate(
            id = templateId,
            name = preset.name,
            description = preset.description,
            defaultCategory = preset.category,
            sortOrder = 0,
            updatedAtEpochMs = nowEpochMs,
            exercises = items,
        )
    }
}
