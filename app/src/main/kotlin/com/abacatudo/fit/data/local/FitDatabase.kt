package com.abacatudo.fit.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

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
    version = 2,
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

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE exercises ADD COLUMN isFavorite INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun create(context: Context): FitDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                FitDatabase::class.java,
                DB_NAME,
            )
                .addMigrations(MIGRATION_1_2)
                .build()
    }
}
