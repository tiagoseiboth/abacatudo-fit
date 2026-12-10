package com.abacatudo.fit.data.transfer

import com.abacatudo.fit.domain.calc.WorkoutCalculators
import com.abacatudo.fit.domain.model.Exercise
import com.abacatudo.fit.domain.model.MuscleGroup
import com.abacatudo.fit.domain.model.TemplateExerciseItem
import com.abacatudo.fit.domain.model.TrackingType
import com.abacatudo.fit.domain.model.ViewPairType
import com.abacatudo.fit.domain.model.WorkoutCategory
import com.abacatudo.fit.domain.model.WorkoutTemplate
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.UUID

@Serializable
data class SharedTemplateEnvelope(
    val schemaVersion: Int = 1,
    val app: String = "abacatudo_fit",
    val name: String,
    val description: String = "",
    val defaultCategory: String = WorkoutCategory.STRENGTH.rawValue,
    val exercises: List<SharedTemplateExerciseDto>,
)

@Serializable
data class SharedTemplateExerciseDto(
    val slug: String = "",
    val name: String,
    val primaryMuscle: String = MuscleGroup.CHEST.rawValue,
    val equipment: String = "Livre",
    val trackingType: String = TrackingType.WEIGHT_REPS.rawValue,
    val supersetGroupId: String? = null,
    val targetSetsCount: Int = 3,
    val targetRepsLabel: String = "8-12",
    val targetDurationSec: Int? = null,
    val restSec: Int = 90,
    val notes: String = "",
)

data class ImportedTemplatePlan(
    val template: WorkoutTemplate,
    val missingExercisesToCreate: List<Exercise>,
)

object TemplateTransferSerializer {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    fun exportToJson(
        template: WorkoutTemplate,
        exercisesById: Map<String, Exercise>,
    ): String {
        val dto = SharedTemplateEnvelope(
            schemaVersion = 1,
            name = template.name.trim(),
            description = template.description.trim(),
            defaultCategory = template.defaultCategory.rawValue,
            exercises = template.exercises.sortedBy { it.orderIndex }.mapNotNull { item ->
                val ex = exercisesById[item.exerciseId] ?: return@mapNotNull null
                SharedTemplateExerciseDto(
                    slug = ex.slug,
                    name = ex.name,
                    primaryMuscle = ex.primaryMuscle.rawValue,
                    equipment = ex.equipment,
                    trackingType = ex.trackingType.rawValue,
                    supersetGroupId = item.supersetGroupId,
                    targetSetsCount = item.targetSetsCount,
                    targetRepsLabel = item.targetRepsLabel,
                    targetDurationSec = item.targetDurationSec,
                    restSec = item.restSec,
                    notes = item.notes,
                )
            },
        )
        return json.encodeToString(SharedTemplateEnvelope.serializer(), dto)
    }

    fun exportToWhatsappText(
        template: WorkoutTemplate,
        exercisesById: Map<String, Exercise>,
    ): String = buildString {
        appendLine("🏋️ *${template.name}*")
        if (template.description.isNotBlank()) {
            appendLine(template.description.trim())
        }
        appendLine()
        template.exercises.sortedBy { it.orderIndex }.forEachIndexed { idx, item ->
            val ex = exercisesById[item.exerciseId]
            val name = ex?.name ?: "Exercício"
            val target = if (item.targetDurationSec != null && item.targetDurationSec > 0) {
                "${item.targetSetsCount}×${WorkoutCalculators.formatDurationMmSs(item.targetDurationSec)}"
            } else {
                "${item.targetSetsCount}×${item.targetRepsLabel}"
            }
            val ss = item.supersetGroupId?.takeIf { it.isNotBlank() }?.let { " [Bi-set]" } ?: ""
            appendLine("${idx + 1}. $name — $target (descanso ${item.restSec}s)$ss")
            if (item.notes.isNotBlank()) {
                appendLine("   ↳ ${item.notes.trim()}")
            }
        }
        appendLine()
        append("Criado no Abacatudo Fit")
    }

    fun importFromJson(
        rawJson: String,
        existingExercises: List<Exercise>,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): Result<ImportedTemplatePlan> {
        val clean = rawJson.trimStart('\uFEFF').trim()
        if (clean.isBlank()) {
            return Result.failure(IllegalArgumentException("Arquivo ou texto de ficha vazio."))
        }
        val env = runCatching {
            json.decodeFromString(SharedTemplateEnvelope.serializer(), clean)
        }.getOrElse {
            return Result.failure(IllegalArgumentException("Formato de ficha inválido."))
        }
        if (env.name.isBlank() || env.exercises.isEmpty()) {
            return Result.failure(IllegalArgumentException("A ficha precisa ter nome e ao menos 1 exercício."))
        }

        val bySlug = existingExercises.associateBy { it.slug.lowercase() }
        val byNormName = existingExercises.associateBy { WorkoutCalculators.normalizeSearchText(it.name) }
        val newCustomByKey = linkedMapOf<String, Exercise>()
        val templateId = "tpl_imp_${UUID.randomUUID()}"

        val mappedItems = env.exercises.mapIndexed { idx, dto ->
            val cleanSlug = dto.slug.trim().lowercase()
            val cleanNorm = WorkoutCalculators.normalizeSearchText(dto.name)
            val matched = bySlug[cleanSlug] ?: byNormName[cleanNorm] ?: newCustomByKey[cleanNorm]
            val exercise = matched ?: run {
                val customId = "custom_${UUID.randomUUID()}"
                val slug = (cleanSlug.takeIf { it.isNotBlank() } ?: cleanNorm.replace(Regex("[^a-z0-9]+"), "_")) +
                    "_${customId.takeLast(6)}"
                Exercise(
                    id = customId,
                    slug = slug,
                    name = dto.name.trim().take(100),
                    primaryMuscle = MuscleGroup.fromRaw(dto.primaryMuscle),
                    equipment = dto.equipment.ifBlank { "Livre" },
                    trackingType = TrackingType.fromRaw(dto.trackingType),
                    illustrationKey = "squat",
                    viewPairType = ViewPairType.LATERAL_FRONT,
                    instructionsText = "Exercício importado de ficha compartilhada.",
                    defaultRestSec = dto.restSec.coerceIn(15, 600),
                    isCustom = true,
                    updatedAtEpochMs = nowEpochMs,
                ).also { newCustomByKey[cleanNorm] = it }
            }

            TemplateExerciseItem(
                id = "${templateId}_$idx",
                templateId = templateId,
                exerciseId = exercise.id,
                orderIndex = idx,
                supersetGroupId = dto.supersetGroupId?.takeIf { it.isNotBlank() },
                targetSetsCount = dto.targetSetsCount.coerceIn(1, 20),
                targetRepsLabel = dto.targetRepsLabel.ifBlank { "8-12" }.take(24),
                targetDurationSec = dto.targetDurationSec?.takeIf { it > 0 },
                restSec = dto.restSec.coerceIn(10, 600),
                notes = dto.notes.trim().take(200),
            )
        }

        val template = WorkoutTemplate(
            id = templateId,
            name = env.name.trim().take(80),
            description = env.description.trim().take(240),
            defaultCategory = WorkoutCategory.fromRaw(env.defaultCategory),
            sortOrder = 0,
            updatedAtEpochMs = nowEpochMs,
            exercises = mappedItems,
        )

        return Result.success(
            ImportedTemplatePlan(
                template = template,
                missingExercisesToCreate = newCustomByKey.values.toList(),
            ),
        )
    }
}
