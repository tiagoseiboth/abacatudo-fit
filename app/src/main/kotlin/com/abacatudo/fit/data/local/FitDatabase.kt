package com.abacatudo.fit.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ExerciseEntity::class,
        ExerciseMediaEntity::class,
        WorkoutTemplateEntity::class,
        TemplateExerciseEntity::class,
        WorkoutSessionEntity::class,
        SessionExerciseEntity::class,
        SessionSetEntity::class,
        BodyMeasurementEntity::class,
        ProgressPhotoEntity::class,
        CachedAbacatudoGroupEntity::class,
        PendingCheckinUploadEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class FitDatabase : RoomDatabase() {
    abstract fun exerciseDao(): ExerciseDao
    abstract fun templateDao(): TemplateDao
    abstract fun sessionDao(): SessionDao
    abstract fun bodyDao(): BodyDao
    abstract fun socialSyncDao(): SocialSyncDao
    abstract fun backupRestoreDao(): BackupRestoreDao

    companion object {
        private const val DB_NAME = "abacatudo_fit.db"

        fun create(context: Context): FitDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                FitDatabase::class.java,
                DB_NAME,
            ).build()
    }
}
