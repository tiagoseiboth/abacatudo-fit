package com.abacatudo.fit.domain.calc

import com.abacatudo.fit.domain.model.Exercise
import com.abacatudo.fit.domain.model.MuscleGroup
import com.abacatudo.fit.domain.model.TrackingType
import com.abacatudo.fit.domain.model.WorkoutCategory
import kotlinx.serialization.Serializable

enum class WorkoutGoalOption(val rawValue: String, val labelPtBr: String) {
    HYPERTROPHY("hypertrophy", "Hipertrofia"),
    STRENGTH("strength", "Força"),
    CONDITIONING("conditioning", "Condicionamento"),
    MOBILITY("mobility", "Mobilidade"),
}

enum class ExperienceLevelOption(val rawValue: String, val labelPtBr: String) {
    BEGINNER("beginner", "Iniciante"),
    INTERMEDIATE("intermediate", "Intermediário"),
    ADVANCED("advanced", "Avançado"),
}

enum class EquipmentProfileOption(val rawValue: String, val labelPtBr: String) {
    FULL_GYM("full_gym", "Academia completa"),
    DUMBBELLS_BENCH("dumbbells_bench", "Halteres e banco"),
    BODYWEIGHT("bodyweight", "Peso corporal"),
    MACHINES_CABLES("machines_cables", "Máquinas e polia"),
}

@Serializable
data class WorkoutGeneratorRequest(
    val goal: String,
    val level: String,
    val daysPerWeek: Int,
    val durationMin: Int,
    val equipment: String,
    val focusNote: String? = null,
)

@Serializable
data class GeneratedWorkoutExercise(
    val slug: String,
    val name: String,
    val primaryMuscle: String,
    val targetSetsCount: Int,
    val targetRepsLabel: String,
    val targetDurationSec: Int? = null,
    val restSec: Int,
    val notes: String = "",
)

@Serializable
data class GeneratedWorkoutDay(
    val name: String,
    val description: String,
    val category: String,
    val exercises: List<GeneratedWorkoutExercise>,
)

@Serializable
data class GeneratedWorkoutPlan(
    val source: String = "offline",
    val splitLabel: String,
    val rationale: String,
    val notice: String? = null,
    val days: List<GeneratedWorkoutDay>,
)

/** Motor determinístico offline de geração de fichas usando 100% slugs reais do catálogo. */
object OfflineWorkoutGenerator {

    fun generate(
        request: WorkoutGeneratorRequest,
        catalog: List<Exercise>,
        notice: String = "Gerado no modo offline inteligente usando os 121 exercícios do catálogo.",
    ): GeneratedWorkoutPlan {
        val safeDays = request.daysPerWeek.coerceIn(2, 6)
        val maxExPerDay = when {
            request.durationMin <= 30 -> 4
            request.durationMin <= 45 -> 5
            request.durationMin <= 60 -> 6
            else -> 7
        }
        val (splitLabel, blueprints) = buildBlueprints(safeDays, request.goal)
        val (defaultSets, defaultReps, defaultRest) = setsRepsRest(request.goal, request.level)
        val focus = WorkoutCalculators.normalizeSearchText(request.focusNote.orEmpty())
        val available = catalog.filter { !it.isArchived }
        val usedGlobal = mutableSetOf<String>()

        fun pickExercise(muscle: MuscleGroup, usedInDay: Set<String>): Exercise? {
            val byMuscle = available.filter { it.primaryMuscle == muscle }
            val byEq = byMuscle.filter { matchesEquipment(it, request.equipment) }
            val pool = when {
                byEq.isNotEmpty() -> byEq
                byMuscle.isNotEmpty() -> byMuscle
                else -> available
            }
            return pool.sortedWith(
                compareByDescending<Exercise> { if (usedInDay.contains(it.slug)) 0 else 1 }
                    .thenByDescending {
                        if (focus.isNotEmpty() && (WorkoutCalculators.normalizeSearchText(it.name).contains(focus) ||
                                it.primaryMuscle.rawValue.contains(focus))) 1 else 0
                    }
                    .thenByDescending { if (it.isFavorite) 1 else 0 }
                    .thenByDescending { if (usedGlobal.contains(it.slug)) 0 else 1 }
                    .thenBy { it.slug },
            ).firstOrNull()
        }

        val days = blueprints.map { bp ->
            val usedInDay = mutableSetOf<String>()
            val muscles = bp.muscles.toMutableList()
            if (request.goal == "conditioning" && MuscleGroup.CARDIO !in muscles) {
                muscles += MuscleGroup.CARDIO
            }
            val picked = mutableListOf<GeneratedWorkoutExercise>()
            for (muscle in muscles) {
                if (picked.size >= maxExPerDay) break
                val ex = pickExercise(muscle, usedInDay) ?: continue
                if (!usedInDay.add(ex.slug)) continue
                usedGlobal.add(ex.slug)
                val isDuration = ex.trackingType == TrackingType.DURATION_ONLY ||
                    ex.trackingType == TrackingType.DURATION_DISTANCE
                picked += GeneratedWorkoutExercise(
                    slug = ex.slug,
                    name = ex.name,
                    primaryMuscle = ex.primaryMuscle.rawValue,
                    targetSetsCount = if (ex.primaryMuscle == MuscleGroup.CARDIO) 1 else defaultSets,
                    targetRepsLabel = if (isDuration) {
                        if (ex.primaryMuscle == MuscleGroup.CARDIO) "15 min" else "40s"
                    } else {
                        defaultReps
                    },
                    targetDurationSec = if (isDuration) {
                        if (ex.primaryMuscle == MuscleGroup.CARDIO) 900 else 40
                    } else {
                        null
                    },
                    restSec = if (ex.primaryMuscle == MuscleGroup.CARDIO) 60 else defaultRest,
                    notes = "",
                )
            }
            GeneratedWorkoutDay(
                name = bp.name,
                description = bp.description,
                category = bp.category.rawValue,
                exercises = picked,
            )
        }

        return GeneratedWorkoutPlan(
            source = "offline",
            splitLabel = splitLabel,
            rationale = "Divisão $splitLabel ajustada para ${safeDays}x/semana, ~${request.durationMin} min (${request.level}).",
            notice = notice,
            days = days,
        )
    }

    private fun matchesEquipment(ex: Exercise, profile: String): Boolean {
        val eq = WorkoutCalculators.normalizeSearchText(ex.equipment)
        return when (profile) {
            "full_gym" -> true
            "bodyweight" -> listOf("corpo", "colchonete", "livre", "barra fixa", "solo", "parede", "corda", "nenhum")
                .any { eq.contains(it) }
            "dumbbells_bench" -> listOf("halter", "banco", "corpo", "colchonete", "livre", "solo")
                .any { eq.contains(it) }
            else -> listOf("maquina", "polia", "cabo", "smith", "leg", "cadeira", "mesa", "crossover", "pec deck", "corpo", "banco")
                .any { eq.contains(it) }
        }
    }

    private fun setsRepsRest(goal: String, level: String): Triple<Int, String, Int> {
        val bonus = if (level == "advanced") 1 else 0
        return when (goal) {
            "strength" -> Triple((3 + bonus + if (level == "intermediate") 1 else 0).coerceAtMost(5), "4-6", 150)
            "conditioning" -> Triple(3, "12-15", 45)
            "mobility" -> Triple(2, "40s", 30)
            else -> Triple(3 + bonus, "8-12", 90)
        }
    }

    private data class DayBlueprint(
        val name: String,
        val description: String,
        val category: WorkoutCategory,
        val muscles: List<MuscleGroup>,
    )

    private fun buildBlueprints(days: Int, goal: String): Pair<String, List<DayBlueprint>> {
        if (goal == "mobility") {
            val list = (0 until days).map { idx ->
                DayBlueprint(
                    "Mobilidade ${('A' + idx)} — Corpo Todo",
                    "Sequência de amplitude articular, postura e recuperação ativa.",
                    WorkoutCategory.MOBILITY,
                    listOf(MuscleGroup.MOBILITY, MuscleGroup.CORE, MuscleGroup.POSTERIOR_GLUTES, MuscleGroup.SHOULDERS),
                )
            }
            return "Fluxos de Mobilidade & Alongamento" to list
        }
        if (days <= 2) {
            return "Full Body 2x" to listOf(
                DayBlueprint("Full Body A", "Peito, costas, quadríceps e core.", WorkoutCategory.STRENGTH,
                    listOf(MuscleGroup.CHEST, MuscleGroup.BACK, MuscleGroup.QUADS, MuscleGroup.SHOULDERS, MuscleGroup.CORE)),
                DayBlueprint("Full Body B", "Posterior, costas, ombros e braços.", WorkoutCategory.STRENGTH,
                    listOf(MuscleGroup.POSTERIOR_GLUTES, MuscleGroup.BACK, MuscleGroup.CHEST, MuscleGroup.BICEPS, MuscleGroup.TRICEPS, MuscleGroup.CALVES)),
            )
        }
        if (days == 3) {
            return "Push / Pull / Legs (ABC)" to listOf(
                DayBlueprint("Treino A — Empurrar (Push)", "Peitoral, deltoides e tríceps.", WorkoutCategory.STRENGTH,
                    listOf(MuscleGroup.CHEST, MuscleGroup.CHEST, MuscleGroup.SHOULDERS, MuscleGroup.SHOULDERS, MuscleGroup.TRICEPS)),
                DayBlueprint("Treino B — Puxar (Pull)", "Costas, posterior de ombro e bíceps.", WorkoutCategory.STRENGTH,
                    listOf(MuscleGroup.BACK, MuscleGroup.BACK, MuscleGroup.SHOULDERS, MuscleGroup.BICEPS, MuscleGroup.FOREARMS)),
                DayBlueprint("Treino C — Pernas e Core", "Quadríceps, posterior, panturrilha e core.", WorkoutCategory.STRENGTH,
                    listOf(MuscleGroup.QUADS, MuscleGroup.QUADS, MuscleGroup.POSTERIOR_GLUTES, MuscleGroup.CALVES, MuscleGroup.CORE)),
            )
        }
        if (days == 4) {
            return "Upper / Lower (ABCD)" to listOf(
                DayBlueprint("Treino A — Superiores (Força)", "Peito, costas, ombros e braços.", WorkoutCategory.STRENGTH,
                    listOf(MuscleGroup.CHEST, MuscleGroup.BACK, MuscleGroup.SHOULDERS, MuscleGroup.BICEPS, MuscleGroup.TRICEPS)),
                DayBlueprint("Treino B — Inferiores (Quadríceps)", "Quadríceps, glúteos e panturrilha.", WorkoutCategory.STRENGTH,
                    listOf(MuscleGroup.QUADS, MuscleGroup.QUADS, MuscleGroup.POSTERIOR_GLUTES, MuscleGroup.CALVES, MuscleGroup.CORE)),
                DayBlueprint("Treino C — Superiores (Volume)", "Variações para hipertrofia superior.", WorkoutCategory.STRENGTH,
                    listOf(MuscleGroup.BACK, MuscleGroup.CHEST, MuscleGroup.SHOULDERS, MuscleGroup.TRICEPS, MuscleGroup.BICEPS)),
                DayBlueprint("Treino D — Inferiores (Posterior)", "Posterior, glúteos e core.", WorkoutCategory.STRENGTH,
                    listOf(MuscleGroup.POSTERIOR_GLUTES, MuscleGroup.POSTERIOR_GLUTES, MuscleGroup.QUADS, MuscleGroup.CALVES, MuscleGroup.CORE)),
            )
        }
        val base = mutableListOf(
            DayBlueprint("Treino A — Push", "Peito, ombros e tríceps.", WorkoutCategory.STRENGTH,
                listOf(MuscleGroup.CHEST, MuscleGroup.CHEST, MuscleGroup.SHOULDERS, MuscleGroup.TRICEPS, MuscleGroup.TRICEPS)),
            DayBlueprint("Treino B — Pull", "Costas, bíceps e antebraço.", WorkoutCategory.STRENGTH,
                listOf(MuscleGroup.BACK, MuscleGroup.BACK, MuscleGroup.SHOULDERS, MuscleGroup.BICEPS, MuscleGroup.FOREARMS)),
            DayBlueprint("Treino C — Legs", "Quadríceps, posterior e panturrilha.", WorkoutCategory.STRENGTH,
                listOf(MuscleGroup.QUADS, MuscleGroup.QUADS, MuscleGroup.POSTERIOR_GLUTES, MuscleGroup.CALVES, MuscleGroup.CORE)),
            DayBlueprint("Treino D — Upper", "Peito, costas e ombros equilibrados.", WorkoutCategory.STRENGTH,
                listOf(MuscleGroup.CHEST, MuscleGroup.BACK, MuscleGroup.SHOULDERS, MuscleGroup.BICEPS, MuscleGroup.TRICEPS)),
            DayBlueprint("Treino E — Lower + Core", "Posterior, glúteos, quadríceps e core.", WorkoutCategory.STRENGTH,
                listOf(MuscleGroup.POSTERIOR_GLUTES, MuscleGroup.QUADS, MuscleGroup.CALVES, MuscleGroup.CORE, MuscleGroup.MOBILITY)),
        )
        if (days >= 6) {
            base += DayBlueprint(
                "Treino F — Condicionamento & Mobilidade",
                "Cardio, core e mobilidade articular.",
                if (goal == "conditioning") WorkoutCategory.CARDIO else WorkoutCategory.MOBILITY,
                listOf(MuscleGroup.CARDIO, MuscleGroup.CORE, MuscleGroup.MOBILITY, MuscleGroup.POSTERIOR_GLUTES),
            )
            return "PPL + Upper/Lower + Condicionamento" to base
        }
        return "PPL + Upper/Lower (5x)" to base
    }
}
