package com.abacatudo.fit

import com.abacatudo.fit.data.transfer.BackupDataPayloadDto
import com.abacatudo.fit.data.transfer.BackupExerciseDto
import com.abacatudo.fit.data.transfer.BackupPreferencesDto
import com.abacatudo.fit.data.transfer.toBackupDto
import com.abacatudo.fit.data.transfer.toEntity
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class BackupRetrocompatTest {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun decodesLegacyV180PayloadWithSafeQolDefaults() {
        val legacyJson = """
            {
              "schemaVersion": 1,
              "preferences": {
                "themeMode": "dark",
                "defaultRestSec": 75,
                "weeklyWorkoutGoal": 5
              },
              "exercises": [
                {
                  "id": "seed_supino_reto_barra",
                  "slug": "supino_reto_barra",
                  "name": "Supino reto com barra",
                  "primaryMuscle": "chest",
                  "secondaryMusclesCsv": "triceps",
                  "equipment": "Barra e banco reto",
                  "trackingType": "weight_reps",
                  "illustrationKey": "bench_press_flat",
                  "viewPairType": "lateral_top",
                  "instructionsText": "Desça controlado.",
                  "commonMistakesText": "",
                  "defaultRestSec": 120,
                  "isCustom": 0,
                  "isArchived": 0,
                  "updatedAtEpochMs": 100
                }
              ]
            }
        """.trimIndent()

        val payload = json.decodeFromString(BackupDataPayloadDto.serializer(), legacyJson)
        assertEquals(true, payload.preferences.keepScreenOnDuringWorkout)
        assertEquals(2.5, payload.preferences.quickWeightStepKg, 0.001)
        assertEquals(5, payload.preferences.weeklyWorkoutGoal)
        assertEquals(0, payload.exercises.first().isFavorite)

        val entity = payload.exercises.first().toEntity()
        assertEquals(0, entity.isFavorite)
    }

    @Test
    fun roundTripsNewFavoriteAndQolPreferences() {
        val original = BackupDataPayloadDto(
            preferences = BackupPreferencesDto(
                keepScreenOnDuringWorkout = false,
                quickWeightStepKg = 5.0,
            ),
            exercises = listOf(
                BackupExerciseDto(
                    id = "ex_1",
                    slug = "supino",
                    name = "Supino",
                    primaryMuscle = "chest",
                    secondaryMusclesCsv = "",
                    equipment = "Barra",
                    trackingType = "weight_reps",
                    illustrationKey = "bench_press_flat",
                    viewPairType = "lateral_top",
                    instructionsText = "Ok",
                    commonMistakesText = "",
                    defaultRestSec = 90,
                    isFavorite = 1,
                ),
            ),
        )
        val encoded = json.encodeToString(original)
        val decoded = json.decodeFromString(BackupDataPayloadDto.serializer(), encoded)
        assertEquals(false, decoded.preferences.keepScreenOnDuringWorkout)
        assertEquals(5.0, decoded.preferences.quickWeightStepKg, 0.001)
        assertEquals(1, decoded.exercises.first().toEntity().toBackupDto().isFavorite)
    }
}
