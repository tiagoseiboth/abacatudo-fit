package com.abacatudo.fit.domain.catalog

import com.abacatudo.fit.domain.model.Exercise

object ExerciseCatalogSeed {
    val all: List<Exercise> by lazy {
        ExerciseCatalogUpperSeed.items +
            ExerciseCatalogLowerCoreSeed.items +
            ExerciseCatalogCardioMobilitySeed.items
    }
}
