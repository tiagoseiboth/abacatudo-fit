package com.abacatudo.fit.data.local

import com.abacatudo.fit.domain.catalog.ExerciseCatalogSeed

/** Popula o catálogo inicial de exercícios sem sobrescrever edições/mídias do usuário. */
class ExerciseCatalogSeeder(private val exerciseDao: ExerciseDao) {

    suspend fun ensureSeeded() {
        val existingIds = exerciseDao.getAllIdsOnce().toHashSet()
        val missing = ExerciseCatalogSeed.all
            .filter { it.id !in existingIds }
            .map { ex ->
                ExerciseEntity(
                    id = ex.id,
                    slug = ex.slug,
                    name = ex.name,
                    primaryMuscle = ex.primaryMuscle.rawValue,
                    secondaryMusclesCsv = ex.secondaryMuscles.joinToString(",") { it.rawValue },
                    equipment = ex.equipment,
                    trackingType = ex.trackingType.rawValue,
                    illustrationKey = ex.illustrationKey,
                    viewPairType = ex.viewPairType.rawValue,
                    instructionsText = ex.instructionsText,
                    commonMistakesText = ex.commonMistakesText,
                    defaultRestSec = ex.defaultRestSec,
                    externalVideoUrl = ex.externalVideoUrl,
                    notes = ex.notes,
                    isCustom = 0,
                    isArchived = 0,
                    updatedAtEpochMs = 0L,
                )
            }
        if (missing.isNotEmpty()) {
            exerciseDao.insertIgnore(missing)
        }
    }
}
